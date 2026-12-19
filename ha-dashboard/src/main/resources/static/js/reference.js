$(function() {
  $("#excel-download").on("click", function() {
    // excelダウンロードを行う
    var form = $("<form></form>", {
      method : "get",
      action : "../healthinforeference/exceldownload"
    });
    form.appendTo(document.body);
    form.submit();
  });

  $("#csv-download").on("click", function() {
    // excelダウンロードを行う
    var form = $("<form></form>", {
      method : "get",
      action : "../healthinforeference/csvdownload"
    });
    form.appendTo(document.body);
    form.submit();
  });

  function updateDateVisibility() {
    const isDirect = $("#healthInfoRegDateSelectFlagTrue").is(":checked");
    $("#toDateWrapper").toggle(!isDirect);
  }

  // 初期状態の反映
  updateDateVisibility();

  // ラジオボタン変更時にイベント発火
  $("#healthInfoRegDateSelectFlagFalse, #healthInfoRegDateSelectFlagTrue").on("change", updateDateVisibility);

});
