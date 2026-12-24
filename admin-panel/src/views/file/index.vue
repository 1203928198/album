<template>
	<div class="file-container">
		<el-card class="box-card">
			<template #header>
				<div class="card-header">
					<span>文件管理</span>
					<div class="buttoon">
						<el-button type="primary" @click="handleUploadFile">上传文件</el-button>
						<el-button type="success" :disabled="delFile.length === 0 || delFile.length > 1" @click="editDialogVisible = true">修改文件</el-button>
						<el-button type="danger" :disabled="delFile.length === 0" @click="delFiles">删除文件</el-button>
						<el-button type="warning" @click="download">导出文件</el-button>
					</div>
				</div>
			</template>

			<el-form :inline="true" :model="searchForm" class="search-form">
				<el-form-item>
					<el-input v-model="searchForm.keyword" placeholder="输入内容进行模糊搜索" clearable />
				</el-form-item>
				<el-form-item>
					<el-button type="primary" @click="search">搜索</el-button>
					<el-button @click="resetForm">重置</el-button>
				</el-form-item>
			</el-form>

			<el-table ref="fileTable" :data="fileList" style="width: 100%;" @selection-change="handleSelectionChange"
				v-loading="isloading" show-overflow-tooltip>
				<el-table-column type="selection" width="55"></el-table-column>
				<el-table-column prop="id" label="ID"></el-table-column>
				<el-table-column prop="type" label="文件类型"></el-table-column>
				<el-table-column prop="createBy" label="创建人"></el-table-column>
				<el-table-column prop="name" label="文件名"></el-table-column>
				<el-table-column prop="size" label="文件大小"></el-table-column>
				<el-table-column prop="updateTime" label="创建时间"></el-table-column>
			</el-table>
			<div class="pagination-container">
				<el-pagination v-if="total" v-model:current-page="searchForm.page" v-model:page-size="searchForm.size" :page-sizes="[10, 20, 50, 100]"
					layout="total, sizes, prev, pager, next, jumper" :total="total" @size-change="handleSizeChange"
					@current-change="handleCurrentChange" />
			</div>
		</el-card>

		<!-- 用于上传文件的对话框 -->
		<el-dialog v-model="fileDialogVisible" title="请选要上传的文件" width="500" center>
			<!-- 【接口对齐】原 action 指向 http://124.223.114.195:6777/api/localStorage?name= 这个后端不存在的端点。
			改为管理端可用的既有上传端点 POST /local-file/upload/dtot：
			它按管理端 token 查 Administrator（LocalFileUploadController.java:220-262），
			与另一个管理端页面同款用法（views/systemConfiguration/shop-link-default/index.vue:661），
			部件名用 el-upload 默认的 file，正好匹配 LocalFileUploadDTO.file。 -->
			<el-upload ref="upload" class="upload-demo" drag :before-upload="beforeUpLoadFile"
				:action="`${getPreferredUploadBaseURL()}/local-file/upload/dtot`" :auto-upload="false"
				:headers="headers" :on-success="uploadFileSuccess">
				<el-icon class="el-icon--upload"><upload-filled /></el-icon>
				<div class="el-upload__text">
					将文件拖动到此或 <em>点击以上传</em>
				</div>
				<template #tip>
					<div class="el-upload__tip">
						可以上传任意文件，最大不超过100MB
					</div>
				</template>
			</el-upload>
			<template #footer>
				<div class="dialog-footer">
					<el-button @click="fileDialogVisible = false">取消</el-button>
					<el-button type="primary" @click="uploadFile">
						确定
					</el-button>
				</div>
			</template>
		</el-dialog>
		<!-- 修改文件的对话框 -->
		<el-dialog v-model="editDialogVisible" title="编辑文件" width="500" center>
			<el-form :model="module">
				<el-form-item label="文件名">
					<el-input v-model="editModel.name"></el-input>
				</el-form-item>
			</el-form>
			<template #footer>
				<div class="dialog-footer">
					<el-button @click="editDialogVisible = false">取消</el-button>
					<el-button type="primary" @click="editFileConfirm">
						确定
					</el-button>
				</div>
			</template>
		</el-dialog>
	</div>
</template>
<script setup>
	import {
		onMounted,
		ref,
		toRaw
	} from 'vue';
	import {
		getLocalStorage,
		delLocalStorage,
		updateAdmin,
		exportFile,
		editFile,
		searchFile
	} from "@/api"
	import {
		useStore
	} from 'vuex';
	import {
		ElMessage,
		ElMessageBox
	} from 'element-plus';
	import {
		parseTime,
		base64ToBlob,
		downloadBlob
	} from "@/utils"
	// 上传对话框的 action 需要拼出后端地址（与 views/message/chat/index.vue:214 用法一致）
	import { getPreferredUploadBaseURL } from "@/config/env"

	const upload = ref(null)
	const store = useStore()
	const searchForm = ref({
		keyword: "",
		page: 1,
		size: 10
	})
	const editModel = ref({
		name: ""
	})
	const isloading = ref(false)
	const fileDialogVisible = ref(false)
	const editDialogVisible = ref(false)
	const fileName = ref("")
	const imgName = ref("")
	const fileList = ref([])
	const headers = {
		'Authorization': store.state.token
	}
	const total = ref(0)
	const storageList = ref([])
	// 多选删除需要的id
	const delFile = ref([])
	
	
	// 页码变化
	const handleCurrentChange = (newPage) => {
		searchForm.value.page = newPage
		storageSync()
	}
	
	// 每页条数变化
	const handleSizeChange = (newSize) => {
		searchForm.value.size = newSize
		// searchForm.value.size = 1
		storageSync()
	}
	
	
	const storageSync = async () => {
		isloading.value = true
		getLocalStorage({
			page: searchForm.value.page,
			size: searchForm.value.size
		}).then(res => {
			// 【接口对齐】getLocalStorage 已指向新增端点 GET /admin/local-file/page
			// （AdminLocalFileController.pageFiles），返回 Result<PageResult<LocalFileItemDTO>>：
			// 业务数据在 res.data.data（utils/request.js:91 返回完整 axios 响应），
			// 分页字段是 items/total（PageResult.java:13,19），不是旧契约的 content/totalElements。
			const pageData = (res.data && res.data.data) || {}
			fileList.value = pageData.items || []
			total.value = pageData.total || 0
			isloading.value = false
		}).catch(error => {
			// 保持原有 loading 收尾行为（此处只记录日志，提示仍由 request 拦截器统一弹出）
			console.error('获取文件列表失败', error)
			isloading.value = false
		})
	}

	onMounted(() => {
		storageSync()
	})
	// 上传文件
	const handleUploadFile = () => {
		fileDialogVisible.value = true
	}
	const beforeUpLoadFile = (file) => {
		console.log(file)
		let isLt2M = true
		isLt2M = file.size / 1024 / 1024 < 100
		if (!isLt2M) {
			ElMessage.error('上传文件大小不能超过 100MB!')
		}
		fileName.value = file.name
		return isLt2M
	}
	// 手动上传
	const uploadFile = () => {
		upload.value.submit()
		// getLocalStorage()
	}
	// 上传完成后的回调
	const uploadFileSuccess = () => {
		fileDialogVisible.value = false
		upload.value.clearFiles()
		ElMessage.success('文件上传成功')
		storageSync()
	}
	//上传图片
	// const handleUploadImg = () => {
	// 	imageDialogVisible.value = true
	// }
	// table表格选中后的回调
	const handleSelectionChange = (e) => {
		delFile.value = [...e]
		console.log('allcheckfile--->',delFile.value)
		if(delFile.value.length === 1) {
			editModel.value = delFile.value[0]
		}
	}

	// 删除操作
	const delFiles = () => {
		ElMessageBox.confirm("确认删除这些文件吗", "提示", {
			confirmButtonText: '确认',
			cancelButtonText: '取消',
			type: 'warning',
		}).then(() => {
			// 【接口对齐】后端删除端点是 DELETE /local-file/delete?filePath=（按路径删，无 id 维度），
			// 因此这里收集列表项的 path 而不是 id（id 是路径哈希，仅作表格行标识）。
			// path 必须是列表接口返回的绝对路径形态（如 F:/AI/DP/javaitem/uploads/a.jpg）；
			// 不能传上传响应里的 filePath（/F:/... 在 Windows 上 Paths.get 抛 InvalidPathException，删除必失败）。
			let paths = []
			delFile.value.forEach(item => {
				paths.push(toRaw(item).path)
			})
			console.log(paths)
			delLocalStorage(paths).then(res => {
				console.log('del===>', res)
				if (res.status === 200) {
					storageSync()
					ElMessage.success("删除成功")
					delFile.value = []
				}
			})
		}).catch(() => {

		})
		// let ids = []
		// delFile.value.forEach(item=> {
		// 	ids.push(toRaw(item).id)
		// })
		// console.log(ids)
		// delLocalStorage(ids).then(res=> {
		// 	console.log('del===>',res)
		// 	if(res.status === 200) {

		// 	}
		// })
	}

	const download = () => {
		exportFile({
			page: searchForm.value.page,
			size: searchForm.value.size
		}).then(response => {
			console.log(response.data instanceof Blob,
				response)
			if (response.status != 200) return
			let url = window.URL.createObjectURL(new Blob([response.data], {type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"}))
			let link = document.createElement('a')
			link.style.display = 'none'
			link.href = url
			link.setAttribute('download', `${new Date().toLocaleDateString()}-${new Date().toLocaleTimeString()}.xlsx`)
			document.body.appendChild(link)
			link.click()
			document.body.removeChild(link)
		})
	}
	
	const editFileConfirm = ()=> {
		editFile(editModel.value).then(res=> {
			editDialogVisible.value = false
			editModel.value = {}
			storageSync()
			delFile.value = []
		})
		console.log(delFile.value)
	}
	
	const search = ()=> {
		searchFile({
			page: searchForm.value.page,
			size: searchForm.value.size,
			keyword: searchForm.value.keyword
		}).then(res=> {
			// 【接口对齐】searchFile 同样指向 GET /admin/local-file/page（keyword 过滤），
			// 分页字段为 items/total；同时同步 total，避免分页器总数与筛选结果不一致。
			const pageData = (res.data && res.data.data) || {}
			fileList.value = pageData.items || []
			total.value = pageData.total || 0
		})
	}
	
	const resetForm = ()=> {
		searchForm.value.keyword = ""
		storageSync()
	}
</script>
<style lang="scss" scoped>
	.file-container {
		.box-card {
			.card-header {
				display: flex;
				justify-content: space-between;
				align-items: center;
			}
			.pagination-container {
				margin-top: 20px;
				display: flex;
				justify-content: flex-end;
			}
		}
	}
</style>