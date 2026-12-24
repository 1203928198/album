<template>
  <div class="profile-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>个人信息</span>
          <el-button 
            type="primary" 
            size="small" 
            @click="isEditing = true" 
            v-if="!isEditing"
          >
            编辑资料
          </el-button>
          <div v-else>
            <el-button type="primary" size="small" @click="saveProfile">保存</el-button>
            <el-button size="small" @click="cancelEdit">取消</el-button>
          </div>
        </div>
      </template>
      
      <div class="user-profile">
        <div class="avatar-container">
          <img :src="userForm.avatar" alt="" />
          <div class="avatar-upload">
            <el-upload
                class="avatar-uploader"
                :auto-upload="true"
                :show-file-list="false"
                :on-success="handleAvatarSuccess"
                :before-upload="beforeAvatarUpload"
                :http-request="customAvatarUpload"
                :headers="headers"
            >
              <el-button size="small" type="primary">更换头像</el-button>
            </el-upload>
          </div>
        </div>
        
        <div class="info-container">
          <el-form ref="profileForm" :model="userForm" :disabled="!isEditing" label-width="100px">
            <el-form-item label="用户名">
              <el-input v-model="userForm.userName" disabled />
            </el-form-item>
            <el-form-item label="真实姓名">
              <el-input v-model="userForm.realName" />
            </el-form-item>
            <el-form-item label="手机号码">
              <el-input v-model="userForm.phone" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="userForm.email" />
            </el-form-item>
<!--            <el-form-item label="角色">
              <el-input v-model="userForm.role" disabled />
            </el-form-item>-->
            <el-form-item label="最后登录时间">
              <el-input v-model="userForm.lastLoginTime" disabled />
            </el-form-item>
          </el-form>
        </div>
      </div>
    </el-card>
    
<!--    <el-card class="box-card security-card">
      <template #header>
        <div class="card-header">
          <span>安全设置</span>
        </div>
      </template>
      
      <div class="security-items">
        <div class="security-item">
          <div class="security-info">
            <h4>账号密码</h4>
            <p>定期更换密码可以保护账号安全</p>
          </div>
          <el-button type="primary" link @click="goToPasswordChange">修改密码</el-button>
        </div>
        
        <div class="security-item">
          <div class="security-info">
            <h4>绑定手机</h4>
            <p>已绑定手机：{{ maskPhone(userForm.phone) }}</p>
          </div>
          <el-button type="primary" link @click="isEditing = true">修改</el-button>
        </div>
        
        <div class="security-item">
          <div class="security-info">
            <h4>登录日志</h4>
            <p>查看您的账号登录记录</p>
          </div>
          <el-button type="primary" link @click="showLoginLogs">查看记录</el-button>
        </div>
      </div>
    </el-card>-->
    
    <!-- 登录日志对话框 -->
    <el-dialog
      v-model="loginLogsVisible"
      title="登录日志"
      width="600px"
    >
      <el-table :data="loginLogs" style="width: 100%">
        <el-table-column prop="time" label="登录时间" width="180" />
        <el-table-column prop="ip" label="IP地址" width="180" />
        <el-table-column prop="location" label="登录地点" />
        <el-table-column prop="device" label="设备信息" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
	
import { ref, reactive, onMounted, toRaw } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
// import store  from '@/store'
import { useStore } from 'vuex'
import {getAuthInfo, updateAdministrator, upLoadAvatar, upLoadImg} from '@/api'

const store = useStore()
const router = useRouter()
const isEditing = ref(false)
const loginLogsVisible = ref(false)
// const headers = ref({"Authorization": localStorage.getItem("token"), })
const headers = {
	"Authorization": localStorage.getItem("token"),
	"Content-Type": "multipart/form-data"
}
const fileType = ref("") // 文件类型
const fileName = ref("") // 文件名称
const formData = ref("") // 上传的文件

const avatarUrl = ref("")

const userInfo = toRaw(store.state.userInfo)
// avatarUrl.value = userInfo.avatarName


// 模拟获取用户信息
// const userInfo = ref({
//   username: 'admin',
//   realName: '系统管理员',
//   avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
//   phone: '13800138000',
//   email: 'admin@example.com',
//   role: '超级管理员',
//   lastLoginTime: '2023-07-15 14:30:00'
// })


// 用户表单，用于编辑
const userForm = reactive({
  userName: userInfo.userName,
  realName: userInfo.realName,
  phone: userInfo.phone,
  email: userInfo.email,
  role: userInfo.role,
  lastLoginTime: userInfo.lastLoginTime,
  avatar: userInfo.avatar || 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png' // 设置默认头像})
})

// 模拟登录日志数据
const loginLogs = ref([
  {
    time: '2023-07-15 14:30:00',
    ip: '192.168.1.1',
    location: '北京市',
    device: 'Chrome 96.0.4664.110 / Windows 10'
  },
  {
    time: '2023-07-14 09:15:30',
    ip: '192.168.1.1',
    location: '北京市',
    device: 'Chrome 96.0.4664.110 / Windows 10'
  },
  {
    time: '2023-07-13 18:22:10',
    ip: '192.168.1.1',
    location: '北京市',
    device: 'Safari / iOS 15.2'
  }
])

// 返回掩码后的手机号
const maskPhone = (phone) => {
  if (!phone) return ''
  return phone.replace(/(\d{3})\d{4}(\d{4})/, '$1****$2')
}

// 上传头像前的验证
const beforeAvatarUpload = (file) => {
  const isJPG = file.type === 'image/jpeg' || file.type === 'image/png'
  const isLt2M = file.size / 1024 / 1024 < 2
console.log('file:',file)
  if (!isJPG) {
    ElMessage.error('头像图片只能是 JPG 或 PNG 格式!')
  }
  if (!isLt2M) {
    ElMessage.error('头像图片大小不能超过 2MB!')
  }
  return isJPG && isLt2M
}

// 处理头像上传
const handleAvatarUpload = (options) => {
	console.log('头像：',options)
	
	formData.value = new FormData()
	formData.value.append("avatar", options.file)
	
	upLoadAvatar(formData.value).then(res=> {
		console.log(res)
		// userInfo.user.avatarName = res.data.avata
		store.dispatch("GetAuthInfo")
	})
	// const file = options.file
	// const formData = new FormData()
	
	// formData.append('file', file)
	// console.log(formData.get('file'))
	
	// upLoadAvatar(formData).then(res=> {
	// 	console.log(res)
	// })
	// fileType.value = options.file.type
	// fileName.value = options.file.name
	// avatarUrl = URL.createObjectURL(options)
	// userInfo.avatarName = URL.createObjectURL(options)
  // 模拟上传
 //  setTimeout(() => {
 //    // 模拟新头像URL
 //    ElMessage.success('头像上传成功')
 //  }, 1000)
	// console.log(userInfo.avatarName)
}

// const handleUpImage = (res)=> {
// 	console.log('上传成功：', res)
// 	userInfo.avatarName = res.data.avatar
// 	store.commit("SET_USER_INFO", userInfo)
// }
// const handleFailImage = (fail)=> {
// 	console.log("上传失败：", fail)
// }

// 保存个人资料
const saveProfile = () => {
  // 在实际应用中，这里应该调用API保存个人资料
  
  // 更新userInfo
  userInfo.realName = userForm.realName
  userInfo.phone = userForm.phone
  userInfo.email = userForm.email
  userInfo.avatar = userForm.avatar
  updateAdministrator(userInfo).then(res=> {
    if(res.data && res.data.code === 200){
      ElMessage.success('个人资料更新成功')
    }else{
      ElMessage.error('个人资料更新失败')
    }
  })
  isEditing.value = false
}

// 取消编辑
const cancelEdit = () => {
  // 重置表单为原始数据
  userForm.nickName = userInfo.nickName
  userForm.phone = userInfo.phone
  userForm.email = userInfo.email
  
  isEditing.value = false
}

// 跳转到密码修改页面
const goToPasswordChange = () => {
  router.push('/setting/password')
}

// 显示登录日志
const showLoginLogs = () => {
  loginLogsVisible.value = true
}

// 处理头像上传成功
const handleAvatarSuccess = async (response, uploadFile) => {
  console.log('头像上传响应:', response);

  // 添加对response对象的完整性检查
  if (!response) {
    ElMessage.error('头像上传响应为空');
    return;
  }

  // 检查response.data是否存在
  if (response.data && response.data.code === 200) {
    console.log('头像上传成功:', response.data.data);
    // 从返回数据中获取图片链接并赋值给userForm.avatar字段
    userForm.avatar = response.data.data.fileUrl || response.data.data.url || response.data.data;
    ElMessage.success('头像上传成功');
  } else {
    ElMessage.error(response.data?.message || response.message || '头像上传失败');
  }
};
// 在script setup中添加自定义头像上传函数
const customAvatarUpload = async (options) => {
  console.log('上传头像:', options.file.name);

  // 创建FormData以匹配multipartFile上传要求
  const formData = new FormData();
  formData.append("file", options.file);
  formData.append("path", "/images/");
  formData.append("fileType", "image/avatar");

  try {
    // 调用upLoadImg接口
    const response = await upLoadImg(formData);

    // 检查response是否存在
    if (!response) {
      const errorMessage = '服务器无响应';
      ElMessage.error('头像上传失败: ' + errorMessage);
      options.onError(new Error(errorMessage));
      return Promise.reject(new Error(errorMessage));
    }

    if (response.data && response.data.code === 200) {
      // 直接返回响应，让Element Plus处理onSuccess
      return Promise.resolve(response);
    } else {
      // 上传失败
      const errorMessage = response.data?.message || '上传失败';
      ElMessage.error(errorMessage);
      options.onError(new Error(errorMessage));
      return Promise.reject(new Error(errorMessage));
    }
  } catch (error) {
    // 网络异常或服务器错误处理
    const errorMessage = error.message || '服务器错误';
    console.error('上传失败:', error);
    ElMessage.error('头像上传失败: ' + errorMessage);
    options.onError(new Error(errorMessage));
    return Promise.reject(error);
  }
};

onMounted(() => {
  // 在实际应用中，这里应该调用API获取用户信息
})
</script>

<style lang="scss" scoped>
.profile-container {
  padding: 20px;
  
  .box-card {
    margin-bottom: 20px;
    
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
  }
  
  .user-profile {
    display: flex;
    padding: 20px 0;
    
    .avatar-container {
      margin-right: 40px;
      display: flex;
      flex-direction: column;
      align-items: center;
      
      .avatar-upload {
        margin-top: 10px;
      }
			img {
				width: 100px;
				height: 100px;
				border-radius: 50%;
			}
    }
    
    .info-container {
      flex: 1;
    }
  }
  
  .security-items {
    .security-item {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 15px 0;
      border-bottom: 1px solid #ebeef5;
      
      &:last-child {
        border-bottom: none;
      }
      
      .security-info {
        h4 {
          margin: 0 0 5px 0;
          font-weight: 500;
        }
        
        p {
          margin: 0;
          font-size: 12px;
          color: #909399;
        }
      }
    }
  }
}
</style> 