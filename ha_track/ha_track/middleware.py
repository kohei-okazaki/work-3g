from django.http import HttpResponse, HttpResponseNotAllowed


def health_check(get_response):
    """ターゲットの IP 宛ての疎通確認だけを CommonMiddleware の Host 検証前に処理する。"""

    def middleware(request):
        if request.path_info != "/healthz":
            return get_response(request)
        if request.method != "GET":
            return HttpResponseNotAllowed(["GET"])
        return HttpResponse("ok", content_type="text/plain; charset=utf-8")

    return middleware
