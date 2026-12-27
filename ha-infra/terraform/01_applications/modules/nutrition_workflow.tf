locals {
  nutrition_run = {
    Cluster    = aws_ecs_cluster.main.arn
    LaunchType = "FARGATE"
    Count      = 1
    NetworkConfiguration = {
      AwsvpcConfiguration = {
        AssignPublicIp = "ENABLED"
        Subnets        = aws_subnet.public[*].id
        SecurityGroups = [aws_security_group.shared_db_client.id, aws_security_group.internal_app_client.id]
      }
    }
  }
  # Count=1 の起動拒否に限定する。終了異常・タイムアウトは再投入しない。
  nutrition_start_retry = [{
    ErrorEquals     = ["AmazonECS.Unknown", "ECS.ThrottlingException"]
    IntervalSeconds = 10
    BackoffRate     = 2
    MaxAttempts     = 2
  }]
}

resource "aws_cloudwatch_log_group" "nutrition_workflow" {
  count             = local.nutrition_count
  name              = "/aws/vendedlogs/states/${local.nutrition_name}"
  kms_key_id        = aws_kms_key.nutrition_operations[0].arn
  retention_in_days = 30
}

resource "aws_sfn_state_machine" "nutrition" {
  count    = local.nutrition_count
  name     = local.nutrition_name
  type     = "STANDARD"
  role_arn = aws_iam_role.nutrition_workflow[0].arn

  logging_configuration {
    level                  = "ERROR"
    include_execution_data = false
    log_destination        = "${aws_cloudwatch_log_group.nutrition_workflow[0].arn}:*"
  }

  definition = jsonencode({
    QueryLanguage  = "JSONata"
    StartAt        = "CheckObject"
    TimeoutSeconds = 3000
    States = {
      # EventBridge の * は / にも一致する。手動再実行も同じ検査を通す。
      CheckObject = {
        Type = "Choice"
        Choices = [{
          # 手動の再送は取込IDだけを受け付け、イベントの任意項目では出力を起動しない。
          Condition = "{% $type($states.input) = 'object' and $count($keys($states.input)) = 1 and $type($states.input.exportImportId) = 'string' and $exists($match($states.input.exportImportId, /^[1-9][0-9]{0,18}$/)) %}"
          Next      = "PrepareResend"
          }, {
          Condition = trimspace(<<-JSONATA
            {% (
              $event := $states.input;
              $key := $event.detail.object.key;
              $parts := $split($string($key), '/');
              $date := $parts[2];
              $event.source = 'aws.s3' and $event.`detail-type` = 'Object Created' and
              $event.account = '${data.aws_caller_identity.current.account_id}' and
              $event.detail.bucket.name = '${aws_s3_bucket.app_data.id}' and
              $type($key) = 'string' and $count($parts) = 4 and
              $parts[0] = 'foods' and $parts[1] = 'import' and $parts[3] = '${local.nutrition_file}' and
              $exists($match($date, /^[1-9][0-9]{7}$/)) and (
                $year := $number($substring($date,0,4));
                $month := $number($substring($date,4,2));
                $day := $number($substring($date,6,2));
                $leap := $year % 400 = 0 or ($year % 4 = 0 and $year % 100 != 0);
                $days := [31, $leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
                $month >= 1 and $month <= 12 and $day >= 1 and $day <= $days[$month - 1]
              )
            ) %}
          JSONATA
          )
          Next = "PrepareImport"
        }]
        Default = "Ignored"
      }
      Ignored = {
        Type   = "Succeed"
        Output = { status = "IGNORED" }
      }
      PrepareImport = {
        Type = "Pass"
        Assign = {
          requestId  = "{% $uuid() %}"
          targetDate = "{% $split($states.input.detail.object.key, '/')[2] %}"
        }
        Next = "CheckIdentifiers"
      }
      CheckIdentifiers = {
        Type = "Choice"
        Choices = [{
          Condition = trimspace(<<-JSONATA
            {% (
              $v := $states.input.detail.object.`version-id`;
              $id := $states.input.id;
              $retry := $states.input.retryOf;
              $type($v) = 'string' and $lowercase($v) != 'null' and
              $exists($match($v, /^[a-zA-Z0-9._+=\/~\-]{1,1024}$/)) and
              $type($id) = 'string' and $exists($match($id, /^[a-zA-Z0-9_-]{1,128}$/)) and
              ($not($exists($retry)) or ($type($retry) = 'string' and $exists($match($retry, /^[1-9][0-9]{0,17}$/))))
            ) %}
          JSONATA
          )
          Next = "RunImport"
        }]
        Default = "InvalidEvent"
      }
      InvalidEvent = {
        Type   = "Pass"
        Output = "INVALID_EVENT"
        Next   = "NotifyFailure"
      }

      RunImport = {
        Type           = "Task"
        Resource       = "${local.nutrition_partition}:states:::ecs:runTask.sync"
        TimeoutSeconds = 1800
        Arguments = merge(local.nutrition_run, {
          TaskDefinition = aws_ecs_task_definition.nutrition[0].arn
          Overrides = {
            ContainerOverrides = [{
              Name = local.nutrition_container
              Command = trimspace(<<-JSONATA
                {% (
                  $event := $states.input;
                  $args := [
                    '--spring.batch.job.name=nutritionImportBatchJob',
                    'run.id=' & $requestId, 'targetDate=' & $targetDate, 'requestId=' & $requestId,
                    'bucketName=' & $event.detail.bucket.name,
                    'objectKey=' & $event.detail.object.key,
                    'versionId=' & $event.detail.object.`version-id`,
                    'eventId=' & $event.id
                  ];
                  $exists($event.retryOf) ? $append($args, 'retryOf=' & $event.retryOf) : $args
                ) %}
              JSONATA
              )
            }]
          }
        })
        Retry = local.nutrition_start_retry
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Output = trimspace(<<-JSONATA
            {% (
              $e := $states.errorOutput;
              $cause := $string($e.Cause);
              $e.Error in ['AmazonECS.Unknown','ECS.ThrottlingException','ECS.AccessDeniedException','States.Permissions'] or
                $contains($cause, 'TaskFailedToStart') ? 'START_FAILED' :
                $contains($cause, '"ExitCode"') ? 'JOB_FAILED' : 'RUN_UNCONFIRMED'
            ) %}
          JSONATA
          )
          Next = "NotifyFailure"
        }]
        Output = trimspace(<<-JSONATA
          {% (
            $r := $states.result;
            $c := $r.Containers[0];
            $r.StopCode = 'TaskFailedToStart' ? 'START_FAILED' :
            $not($r.LastStatus = 'STOPPED' and $count($r.Containers) = 1 and
              $c.Name = '${local.nutrition_container}' and $type($c.ExitCode) = 'number') ? 'RUN_UNCONFIRMED' :
            $c.ExitCode = 0 and $r.StopCode = 'EssentialContainerExited' ? 'EXIT_OK' : 'JOB_FAILED'
          ) %}
        JSONATA
        )
        Next = "CheckExit"
      }
      CheckExit = {
        Type    = "Choice"
        Choices = [{ Condition = "{% $states.input = 'EXIT_OK' %}", Next = "ReadReceipt" }]
        Default = "NotifyFailure"
      }
      ReadReceipt = {
        Type           = "Task"
        Resource       = "${local.nutrition_partition}:states:::aws-sdk:s3:getObject"
        TimeoutSeconds = 20
        Arguments = {
          Bucket = aws_s3_bucket.app_data.id
          Key    = "{% 'foods/results/' & $requestId & '.json' %}"
        }
        Output = "{% $parse($states.result.Body) %}"
        Catch  = [{ ErrorEquals = ["States.ALL"], Output = "RECEIPT_UNAVAILABLE", Next = "NotifyFailure" }]
        Next   = "CheckReceipt"
      }
      CheckReceipt = {
        Type = "Choice"
        Choices = [{
          Condition = trimspace(<<-JSONATA
            {% (
              $r := $states.input;
              $validId := function($id) { $type($id) = 'number' and $id > 0 and $id <= 9007199254740991 and $floor($id) = $id };
              $type($r) = 'object' and $type($r.requestId) = 'string' and $r.requestId = $requestId and
              $type($r.targetDate) = 'string' and $r.targetDate = $targetDate and $type($r.status) = 'string' and
              $validId($r.importId) and (
                ($r.status = 'PUBLISHED' and $validId($r.publishedVersionId)) or
                ($r.status = 'DUPLICATE' and $r.publishedVersionId = null)
              )
            ) %}
          JSONATA
          )
          Next = "CheckPublication"
        }]
        Default = "InvalidReceipt"
      }
      InvalidReceipt = {
        Type   = "Pass"
        Output = "INVALID_RECEIPT"
        Next   = "NotifyFailure"
      }
      CheckPublication = {
        Type = "Choice"
        Choices = [{
          Condition = "{% $states.input.status = 'PUBLISHED' %}"
          Assign    = { exportId = "{% $string($states.input.importId) %}" }
          Next      = "RunExport"
        }]
        Default = "Duplicate"
      }
      Duplicate = { Type = "Succeed" }

      PrepareResend = {
        Type   = "Pass"
        Assign = { requestId = "{% $uuid() %}", exportId = "{% $states.input.exportImportId %}" }
        Next   = "RunExport"
      }
      RunExport = {
        Type           = "Task"
        Resource       = "${local.nutrition_partition}:states:::ecs:runTask.sync"
        TimeoutSeconds = 900
        Arguments = merge(local.nutrition_run, {
          TaskDefinition = aws_ecs_task_definition.nutrition_export[0].arn
          Overrides = {
            ContainerOverrides = [{
              Name = local.nutrition_export_container
              Command = trimspace(<<-JSONATA
                {% (
                  $r := $states.input;
                  $args := ['--spring.batch.job.name=nutritionExportBatchJob', 'run.id=' & $requestId,
                    'importId=' & $exportId];
                  $exists($r.publishedVersionId) ?
                    $append($args, ['publishedVersionId=' & $r.publishedVersionId, 'targetDate=' & $r.targetDate]) : $args
                ) %}
              JSONATA
              )
            }]
          }
        })
        Retry = local.nutrition_start_retry
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Output = trimspace(<<-JSONATA
            {% (
              $e := $states.errorOutput;
              $cause := $string($e.Cause);
              $e.Error in ['AmazonECS.Unknown','ECS.ThrottlingException','ECS.AccessDeniedException','States.Permissions'] or
                $contains($cause, 'TaskFailedToStart') ? 'EXPORT_START_FAILED' :
                $contains($cause, '"ExitCode"') ? 'EXPORT_JOB_FAILED' : 'EXPORT_RUN_UNCONFIRMED'
            ) %}
          JSONATA
          )
          Next = "NotifyFailure"
        }]
        Output = trimspace(<<-JSONATA
          {% (
            $r := $states.result;
            $c := $r.Containers[0];
            $r.StopCode = 'TaskFailedToStart' ? 'EXPORT_START_FAILED' :
            $not($r.LastStatus = 'STOPPED' and $count($r.Containers) = 1 and
              $c.Name = '${local.nutrition_export_container}' and $type($c.ExitCode) = 'number') ? 'EXPORT_RUN_UNCONFIRMED' :
            $c.ExitCode = 0 and $r.StopCode = 'EssentialContainerExited' ? $states.input : 'EXPORT_JOB_FAILED'
          ) %}
        JSONATA
        )
        Next = "CheckExportExit"
      }
      CheckExportExit = {
        Type    = "Choice"
        Choices = [{ Condition = "{% $type($states.input) = 'object' %}", Next = "Exported" }]
        Default = "NotifyFailure"
      }
      Exported = { Type = "Succeed" }

      NotifyFailure = {
        Type           = "Task"
        Resource       = "${local.nutrition_partition}:states:::sns:publish"
        TimeoutSeconds = 15
        Arguments = {
          TopicArn = aws_sns_topic.nutrition[0].arn
          Message = trimspace(<<-JSONATA
            {% $string({
              'version':'1.0', 'source':'custom',
              'content':{
                'title':'Nutrition JobSet failed',
                'description':$states.input & ' | execution=' & $states.context.Execution.Name & ' | requestId=' & $requestId &
                  ($exists($exportId) ? ' | importId=' & $exportId : '')
              }
            }) %}
          JSONATA
          )
        }
        Retry  = [{ ErrorEquals = ["States.ALL"], IntervalSeconds = 2, BackoffRate = 2, MaxAttempts = 2 }]
        Output = "{% $states.input %}"
        Next   = "ImportFailed"
      }
      ImportFailed = {
        Type  = "Fail"
        Error = "{% $states.input %}"
      }
    }
  })

  depends_on = [aws_iam_role_policy.nutrition_workflow]
}
