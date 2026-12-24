<template>
  <AppDocs :flow="flow" />
</template>

<script>
import AppDocs from "~/components/AppDocs.vue";

export default {
  components: {
    AppDocs,
  },
  data: function () {
    return {
      flow: [
        {
          id: "1",
          text: "クエリパラメータ取得・型変換",
          edgeType: "round",
          next: [
            "2"
          ]
        },
        {
          id: "2",
          text: "必須・型変換結果・値域チェック",
          edgeType: "diamond",
          next: [
            "3",
            "100"
          ]
        },
        {
          id: "3",
          text: "性別ごとの定数で予測肺活量を計算<br/>年齢減算分・予測値を小数第3位までfloor",
          edgeType: "round",
          next: [
            "4"
          ]
        },
        {
          id: "4",
          text: "基準肺活量 / 予測肺活量 × 100<br/>小数第3位までfloor",
          edgeType: "round",
          next: [
            "5"
          ]
        },
        {
          id: "5",
          text: "正常レスポンスJSON生成<br/>result=0（数値）",
          edgeType: "round",
          next: [
            "6"
          ]
        },
        {
          id: "6",
          text: "HTTP 200で返却",
          edgeType: "round"
        },
        {
          id: "100",
          text: "入力エラー時のJSON返却<br/>HTTP 400・result=1（数値）・detail",
          edgeType: "round"
        }
      ],
    };
  },
};
</script>
