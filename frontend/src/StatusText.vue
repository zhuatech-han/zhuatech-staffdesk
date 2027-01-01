<!-- 知华科技（上海如静知华信息科技有限公司） · https://www.zhuatech.cn/ · 商业授权微信 zhuatech / zhuatech2 -->
<script setup>
defineProps({ text: { type: String, required: true } });
</script>
<template>
  <span
    class="record-status"
    :class="{
      'record-status--waiting': text === '待复核',
      'record-status--current': text === '进行中',
      'record-status--success': ['启用', '已通过', '已锁账'].includes(text),
      'record-status--error': ['已退回', '已冲销'].includes(text),
    }"
    ><i class="record-status-dot" aria-hidden="true"></i>{{ text || "—" }}</span
  >
</template>
