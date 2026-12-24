<template>
  <view class="uni-forms-lite">
    <slot></slot>
  </view>
</template>

<script>
function isEmpty(value) {
  return value === undefined || value === null || value === '' || (Array.isArray(value) && value.length === 0)
}

export default {
  name: 'UniFormsLite',
  props: {
    model: {
      type: Object,
      default() {
        return {}
      }
    },
    modelValue: {
      type: Object,
      default() {
        return null
      }
    },
    rules: {
      type: Object,
      default() {
        return {}
      }
    }
  },
  methods: {
    async validate() {
      const data = this.modelValue || this.model || {}
      const rules = this.rules || {}

      for (const field of Object.keys(rules)) {
        const value = data[field]
        const fieldRules = Array.isArray(rules[field]) ? rules[field] : (rules[field].rules || [])

        for (const rule of fieldRules) {
          const message = await this.validateRule(rule, value, data)
          if (message) {
            uni.showToast({ title: message, icon: 'none' })
            return Promise.reject('validate')
          }
        }
      }

      return Promise.resolve(data)
    },
    validateRule(rule, value, data) {
      if (!rule) return Promise.resolve('')
      if (rule.required && isEmpty(value)) return Promise.resolve(rule.errorMessage || '请完善必填信息')
      if (rule.minLength && String(value || '').length < rule.minLength) return Promise.resolve(rule.errorMessage || `至少输入${rule.minLength}个字符`)
      if (rule.maxLength && String(value || '').length > rule.maxLength) return Promise.resolve(rule.errorMessage || `最多输入${rule.maxLength}个字符`)
      if (typeof rule.validateFunction === 'function') {
        return new Promise(resolve => {
          try {
            rule.validateFunction(rule, value, data, error => resolve(error || ''))
          } catch (e) {
            resolve(rule.errorMessage || '校验失败')
          }
        })
      }
      return Promise.resolve('')
    },
    clearValidate() {},
    setRules() {},
    validateField() {
      return this.validate()
    }
  }
}
</script>

<style scoped>
.uni-forms-lite {
  width: 100%;
}
</style>
