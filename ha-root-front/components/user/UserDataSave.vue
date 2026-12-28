<template></template>

<script>
const retrieveUrl = "user/";

export default {
  methods: {
    save: function (seqLoginId) {
      return this.$axios.get(retrieveUrl + seqLoginId).then(
        (response) => {
          if (response.data.result == 0) {
            // 正常終了した場合、storeにユーザ情報を保存
            let userData = {
              roles: response.data.roles,
            };
            this.$store.commit("auth/setUserData", userData);
            return true;
          }

          return false;
        },
        (error) => {
          return false;
        },
      );
    },
  },
};
</script>

<style scoped></style>
