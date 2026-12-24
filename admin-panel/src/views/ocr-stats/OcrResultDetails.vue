<template>

  <div class="ocr-result-details">
    <p v-if="row.failReason" class="failure">失败原因：{{ row.failReason }}</p>
    <p v-if="!records.length" class="empty-result">
      {{ row.ocrStatus === 'pending' ? '待识别，暂时没有结果。' : '这条记录没有保存识别结果。' }}
    </p>
    <section v-for="(record, index) in records" :key="record.id ?? index" class="result-record">
      <h4>结果 {{ index + 1 }}</h4>
      <p v-if="record.recognizeTime">识别时间：{{ record.recognizeTime }}</p>
      <p v-if="record.sourceImageUrl" class="source-image-url">原图片：{{ record.sourceImageUrl }}</p>
      <template v-if="record.sourceText">
        <h5>处理原文</h5>
        <pre>{{ record.sourceText }}</pre>
      </template>
      <h5>识别结果</h5>
      <template v-if="isSavedResult(record)">
        <template v-if="parseResult(record.ocrResultJson).recognizedText != null">
          <h5>识别文字</h5>
          <pre>{{ parseResult(record.ocrResultJson).recognizedText || '未识别到文字' }}</pre>
        </template>
        <template v-if="parseResult(record.ocrResultJson).contacts?.length">
          <h5>联系方式</h5>
          <p v-for="(contact, contactIndex) in parseResult(record.ocrResultJson).contacts" :key="contactIndex">{{ contact.value }}</p>
        </template>
        <template v-if="parseResult(record.ocrResultJson).qrData">
          <h5>二维码内容</h5>
          <pre>{{ parseResult(record.ocrResultJson).qrData }}</pre>
        </template>
        <template v-if="parseResult(record.ocrResultJson).processedText != null">
          <h5>处理后文案</h5>
          <pre>{{ parseResult(record.ocrResultJson).processedText || '处理后为空' }}</pre>
        </template>
        <template v-if="parseResult(record.ocrResultJson).savedText != null">
          <h5>实际保存文案</h5>
          <pre>{{ parseResult(record.ocrResultJson).savedText || '保存后为空' }}</pre>
        </template>
        <p v-if="parseResult(record.ocrResultJson).extractedPrice != null">提取价格：{{ parseResult(record.ocrResultJson).extractedPrice }}</p>
        <p v-if="parseResult(record.ocrResultJson).savedPrice != null">实际保存售价：{{ parseResult(record.ocrResultJson).savedPrice }}</p>
        <p v-if="parseResult(record.ocrResultJson).skipReason">跳过原因：{{ parseResult(record.ocrResultJson).skipReason }}</p>
        <pre v-if="!isImageResult(record.ocrResultJson) && !isTextResult(record.ocrResultJson)">{{ formatResult(record.ocrResultJson) }}</pre>
      </template>
      <p v-else class="empty-result">未保存结果内容</p>
      <p v-if="record.hitPrice != null">{{ record.hitPrice ? '命中价格' : '未命中价格' }}</p>
      <p v-if="record.hitContact != null">{{ record.hitContact ? '命中联系方式' : '未命中联系方式' }}</p>
      <p v-if="record.ocrErrorMsg" class="failure">失败原因：{{ record.ocrErrorMsg }}</p>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ row: { type: Object, required: true } })
const records = computed(() => Array.isArray(props.row.resultRecords) ? props.row.resultRecords : [])

function isSavedResult(record) {
  return record.ocrResultJson != null && record.ocrResultJson !== ''
}

function parseResult(value) {
  if (value && typeof value === 'object') return value
  try { return JSON.parse(value) || {} } catch { return {} }
}

function isImageResult(value) {
  const result = parseResult(value)
  return result.recognizedText != null || Array.isArray(result.contacts) || result.qrData != null
}

function isTextResult(value) {
  const result = parseResult(value)
  return ['processedText', 'savedText', 'extractedPrice', 'savedPrice', 'skipReason'].some(key => result[key] != null)
}

function formatResult(value) {
  if (typeof value !== 'string') return JSON.stringify(value, null, 2)
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}
</script>

<style scoped>
.ocr-result-details { color: #606266; font-size: 13px; }
.result-record { margin-bottom: 12px; padding: 14px 16px; border: 1px solid #ebeef5; border-radius: 4px; background: #fafafa; }
h4, h5 { margin: 10px 0; color: #303133; font-size: 13px; font-weight: 600; }
pre { white-space: pre-wrap; overflow-wrap: anywhere; margin: 0; padding: 12px; background: #f5f7fa; font-family: inherit; font-size: inherit; }
.source-image-url { overflow-wrap: anywhere; }
.failure { color: #f56c6c; }
.empty-result { color: #909399; }
</style>
