import json
from datetime import UTC, datetime
from decimal import Decimal, InvalidOperation

from django.utils import timezone
from rest_framework import serializers
from rest_framework.exceptions import ParseError
from rest_framework.parsers import JSONParser


def unique_object(pairs):
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError("Duplicate field")
    return result


def reject_constant(value):
    raise ValueError("Non-finite number")


class HealthInfoParser(JSONParser):
    def parse(self, stream, media_type=None, parser_context=None):
        try:
            return json.loads(
                stream.read().decode("utf-8"),
                object_pairs_hook=unique_object,
                parse_float=Decimal,
                parse_constant=reject_constant,
            )
        except (ValueError, InvalidOperation, RecursionError) as exc:
            raise ParseError() from exc


class StrictSerializer(serializers.Serializer):
    def to_internal_value(self, data):
        if isinstance(data, dict) and data.keys() - self.fields.keys():
            raise serializers.ValidationError({"non_field_errors": ["Unknown field."]})
        return super().to_internal_value(data)


class IdentifierField(serializers.IntegerField):
    def to_internal_value(self, data):
        if not isinstance(data, int) or isinstance(data, bool) or not 1 <= data <= 2**63 - 1:
            self.fail("invalid")
        return data


class MeasurementField(serializers.Field):
    default_error_messages = {"invalid": "Expected a positive DECIMAL(6,3)."}

    def to_internal_value(self, data):
        if not isinstance(data, int | float | Decimal) or isinstance(data, bool):
            self.fail("invalid")
        value = Decimal(str(data))
        if (
            not value.is_finite()
            or not Decimal("0.001") <= value <= Decimal("999.999")
            or value.as_tuple().exponent < -3
        ):
            self.fail("invalid")
        return value


class HealthInfoItemSerializer(StrictSerializer):
    seq_health_info_id = IdentifierField()
    height = MeasurementField()
    weight = MeasurementField()
    body_fat_percentage = MeasurementField(required=False, allow_null=True)
    muscle_mass = MeasurementField(required=False, allow_null=True)
    waist_circumference = MeasurementField(required=False, allow_null=True)
    bmi = MeasurementField()
    standard_weight = MeasurementField()
    created_at = serializers.CharField(trim_whitespace=False)

    def validate(self, attrs):
        percentage = attrs.get("body_fat_percentage")
        muscle = attrs.get("muscle_mass")
        if percentage is not None and percentage >= 100:
            raise serializers.ValidationError({"body_fat_percentage": "Must be below 100."})
        if muscle is not None and muscle > attrs["weight"]:
            raise serializers.ValidationError({"muscle_mass": "Exceeds weight."})
        return attrs

    def validate_created_at(self, value: str):
        if not value.strip():
            raise serializers.ValidationError("Blank timestamp.", code="blank")
        try:
            dt = datetime.strptime(value, "%Y/%m/%d %H:%M:%S")
            if dt.strftime("%Y/%m/%d %H:%M:%S") != value:
                raise ValueError
            aware = timezone.make_aware(dt, timezone.get_current_timezone())
            aware.astimezone(UTC)
            return aware
        except (ValueError, OverflowError) as exc:
            raise serializers.ValidationError(
                "created_at must be specified in 'YYYY/MM/DD HH:MM:SS' format"
            ) from exc


class HealthInfoPayloadSerializer(StrictSerializer):
    seq_user_id = IdentifierField()
    health_infos = HealthInfoItemSerializer(many=True, max_length=100)
    migrate_flg = serializers.BooleanField(required=False)

    def to_internal_value(self, data):
        if (
            isinstance(data, dict)
            and "migrate_flg" in data
            and not isinstance(data["migrate_flg"], bool)
        ):
            raise serializers.ValidationError({"migrate_flg": ["Expected a boolean."]})
        return super().to_internal_value(data)
