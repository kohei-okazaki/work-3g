<template>
  <div v-html="formattedHtml"></div>
</template>

<script setup>
import DOMPurify from "dompurify";
import { computed } from "vue";

const props = defineProps({
  text: String,
});

const formattedHtml = computed(() => {
  if (!DOMPurify.isSupported) return "";

  return DOMPurify.sanitize(props.text ?? "", {
    ALLOWED_TAGS: ["br", "ul", "ol", "li"],
    ALLOWED_ATTR: [],
    ALLOW_ARIA_ATTR: false,
    ALLOW_DATA_ATTR: false,
  });
});
</script>
