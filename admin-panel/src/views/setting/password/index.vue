<template>
  <div class="password-container">
    <el-card class="password-card">
      <template #header>
        <div class="card-header">
          <span>密码修改</span>
        </div>
      </template>
      
      <el-form 
        :model="passwordForm" 
        label-width="120px" 
        :rules="rules"
        ref="passwordFormRef"
        class="password-form"
      >
        <el-form-item label="当前密码" prop="currentPassword">
          <el-input 
            v-model="passwordForm.currentPassword"
            type="password"
            placeholder="请输入当前密码"
            show-password
          />
        </el-form-item>
        
        <el-form-item label="新密码" prop="newPassword">
          <el-input 
            v-model="passwordForm.newPassword"
            type="password"
            placeholder="请输入新密码"
            show-password
          />
        </el-form-item>
        
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input 
            v-model="passwordForm.confirmPassword"
            type="password"
            placeholder="请再次输入新密码"
            show-password
          />
        </el-form-item>
        
        <el-form-item>
          <el-button type="primary" @click="handleSubmit">修改密码</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
      
      <div class="password-tips">
        <h4>密码设置提示：</h4>
        <ul>
          <li>密码长度应不少于8个字符</li>
          <li>密码应包含大小写字母、数字和特殊字符</li>
          <li>不要使用与个人信息相关的密码</li>
          <li>定期更换密码以提高账户安全性</li>
        </ul>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {resetAdministrator, validatPassword} from "@/api";

const passwordFormRef = ref(null)

// 密码表单
const passwordForm = reactive({
  id: '',
  currentPassword: '',
  newPassword: '',
  confirmPassword: ''
})
// 验证当前密码是否正确
const validateCurrentPassword = (rule, value, callback) => {
  console.log("value:   "+value)
  if (value === '') {
    callback(new Error('请输入当前密码'))
  } else {
    let userInfoStr = localStorage.getItem('userInfo');
    console.log("userInfo string:   "+userInfoStr)
    console.log("userInfo string:   "+userInfoStr.id)
    if (userInfoStr) {
      let userInfo = JSON.parse(userInfoStr);
      console.log("user id:   "+userInfo.id)
      // 调用后端接口验证当前密码
      validatPassword({ id: passwordForm.id, currentPassword: value })
          .then(res => {
            if (res.data && res.data.valid) {
              callback()
            } else {
              callback(new Error('当前密码不正确'))
            }
          })
          .catch(() => {
            callback(new Error('密码验证失败'))
          })
    } else {
      callback(new Error('用户信息获取失败'))
    }
  }
}

// 验证新密码是否符合要求
const validateNewPassword = (rule, value, callback) => {
  if (value === '') {
    callback(new Error('请输入新密码'))
  } else if (value.length < 8) {
    callback(new Error('密码长度不能少于8个字符'))
  } else if (!/(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9])/.test(value)) {
    callback(new Error('密码必须包含大小写字母、数字和特殊字符'))
  } else {
    if (passwordForm.confirmPassword !== '') {
      passwordFormRef.value.validateField('confirmPassword')
    }
    callback()
  }
}

// 验证确认密码
const validateConfirmPassword = (rule, value, callback) => {
  if (value === '') {
    callback(new Error('请再次输入新密码'))
  } else if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

// 表单验证规则
const rules = {
  currentPassword: [
    { required: true, validator: validateCurrentPassword, trigger: 'blur' }
  ],
  newPassword: [
    { required: true, validator: validateNewPassword, trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, validator: validateConfirmPassword, trigger: 'blur' }
  ]
}



// 提交表单
const handleSubmit = () => {
  passwordFormRef.value.validate((valid) => {
    if (valid) {
      resetAdministrator({
        id: passwordForm.id,
        password: passwordForm.password,
        newPassword: passwordForm.newPassword
      }).then(() => {
        ElMessage.success('密码修改成功')
      }).catch(error => {
        ElMessage.error('密码修改失败: ' + error.message)
      })
      handleReset()
    }
  })
}

// 重置表单
const handleReset = () => {
  passwordFormRef.value.resetFields()
}
</script>

<style lang="scss" scoped>
.password-container {
  padding: 20px;
  
  .password-card {
    max-width: 600px;
    margin: 0 auto;
    
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .password-form {
      margin-bottom: 20px;
    }
    
    .password-tips {
      background-color: #f8f9fa;
      padding: 15px;
      border-radius: 4px;
      
      h4 {
        margin-top: 0;
        margin-bottom: 10px;
        color: #606266;
      }
      
      ul {
        margin: 0;
        padding-left: 20px;
        
        li {
          line-height: 1.8;
          color: #909399;
        }
      }
    }
  }
}
</style> 