<template>
  <div class="product-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>商品管理</span>
          <div>
            <el-button type="primary" size="small" @click="handleAddProduct">添加商品</el-button>
          </div>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="商品名称/描述/商家"
            clearable
          />
        </el-form-item>
        <!-- <el-form-item>
          <el-select style="width: 100px;" v-model="searchForm.category" placeholder="商品分类" clearable>
            <el-option label="全部" value="" />
            <el-option
              v-for="category in categories"
              :key="category"
              :label="category"
              :value="category"
            />
          </el-select>
        </el-form-item> -->
        <el-form-item>
          <el-select
            style="width: 100px"
            v-model="searchForm.status"
            placeholder="商品状态"
            clearable
          >
            <el-option label="全部" value="" />
            <el-option label="上架" value="1" />
            <el-option label="下架" value="0" />
            <el-option label="售罄" value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="productList" style="width: 100%" v-loading="loading">
        <el-table-column prop="createUserId" label="商家ID" width="100" />
        <el-table-column prop="id" label="商品ID" width="100" />
        <el-table-column
          prop="name"
          label="商品名称"
          min-width="200"
          show-overflow-tooltip
        />
<!--        <el-table-column label="商品图片" width="100">
          <template #default="scope">
            <el-image
              style="width: 60px; height: 60px"
              :src="scope.row.imageList"
              :preview-src-list="[scope.row.imageList]"
              fit="cover"
            />
          </template>
        </el-table-column>-->
        <el-table-column prop="categoryVal" label="分类" width="120" />
        <el-table-column prop="price" label="售价" width="100">
          <template #default="scope"> ¥{{ scope.row.price }} </template>
        </el-table-column>
         <el-table-column prop="inventory" label="库存" width="100" />
        <el-table-column prop="barcode" label="条形码" width="120" />
        <el-table-column prop="productCode" label="货号" width="120" />
        <el-table-column prop="weight" label="重量" width="120" />
        <el-table-column prop="description" label="商品描述" width="120" />
<!--        <el-table-column prop="sales" label="销量" width="100" />-->
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusTagType(scope.row.status)">
              {{ getStatusLabel(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
<!--            <el-button type="primary" link @click="handleCategory(scope.row)"
              >商品分类</el-button
            >-->
            <el-button type="primary" link @click="handleEdit(scope.row)"
              >编辑</el-button
            >
            <el-button
                :type="scope.row.status === 1 ? 'warning' : 'success'"
                link
                @click="handleStatusChange(scope.row)"
            >
              {{ scope.row.status === 1 ? "下架" : "上架" }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(scope.row)"
              >删除</el-button
            >
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
            :current-page="currentPage"
            :page-size="pageSize"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 商品表单对话框 -->
    <el-dialog
      v-model="productDialogVisible"
      :title="isEdit ? '编辑商品' : '添加商品'"
      width="700px"
    >
      <el-form
        ref="productFormRef"
        :model="productForm"
        :rules="productRules"
        label-width="120px"
      >
        <el-form-item label="商家信息" v-if="isEdit">
          <div>
            {{ productForm.id }} - {{ productForm.name }}
          </div>
        </el-form-item>
        <el-form-item label="商品图" prop="imageList">
          <!-- 图片上传区域 -->
          <el-upload
              class="product-image-uploader"
              :auto-upload="false"
              :show-file-list="false"
              :on-change="handleImageUpload"
              :http-request="customUpload"
              multiple
          >
            <el-icon><Plus /></el-icon>
            <div class="upload-text">上传图片</div>
          </el-upload>

          <!-- 图片回显区域 -->
          <div class="image-preview-container" v-if="productForm.imageList.length > 0">
            <div
                v-for="(image, index) in productForm.imageList"
                :key="index"
                class="image-preview-item"
            >
              <el-image
                  :src="image.url"
                  class="preview-image"
                  fit="cover"
                  :preview-src-list="productForm.imageList.map(img => img.url)"
                  :initial-index="index"
              />
<!--              <div class="image-url-display">
                {{ image.url }}
              </div>-->
              <el-button
                  type="danger"
                  size="small"
                  icon="Delete"
                  circle
                  @click="removeImage(index)"
                  class="remove-button"
              />
            </div>
          </div>

          <div class="upload-tip">
            <span>支持JPG、PNG格式，建议尺寸800x800px，最大不超过2MB</span>
          </div>
        </el-form-item>

        <el-form-item label="商品名称" prop="name">
          <el-input v-model="productForm.name" placeholder="请输入商品名称" />
        </el-form-item>
<!--        <el-form-item label="谁可以看" prop="viewer">
          <el-radio-group v-model="productForm.viewer">
            <el-radio label="0">所有人</el-radio>
            <el-radio label="1">仅个人</el-radio>
          </el-radio-group>
        </el-form-item>-->
        <!-- 修改标签分类下拉框为多选模式 -->
        <el-form-item label="标签分类" prop="category">
          <el-select
              v-model="productForm.category"
              placeholder="请选择标签分类"    style="width: 100%;"
              clearable
              multiple
          >
            <el-option
                v-for="category in categories"
                :key="category.id"
                :label="category.name"
                :value="category.id"
            />
          </el-select>
        </el-form-item>
<!--        <el-form-item label="来源" prop="source">
          <el-select v-model="productForm.source" placeholder="请选择来源" style="width: 100%;">
            <el-option
                v-for="source in sourceList"
                :key="source"
                :label="source"
                :value="source"
            />
          </el-select>
        </el-form-item>-->
        <el-form-item label="条形码" prop="barcode">
          <el-input v-model="productForm.barcode" placeholder="请输入条形码" />
        </el-form-item>
        <el-form-item label="货号" prop="productCode">
          <el-input v-model="productForm.productCode" placeholder="请输入货号" />
        </el-form-item>
<!--        <el-form-item label="固定值" prop="productCode">
          <el-radio-group v-model="productForm.productCode">
            <el-radio label="1">固定值</el-radio>
            <el-radio label="0">包邮</el-radio>
            <el-radio label="0">根据买家距离估算</el-radio>
          </el-radio-group>
        </el-form-item>-->
<!--        <el-form-item label="规格" prop="category">
          <el-select v-model="productForm.category" placeholder="请选择商品分类" style="width: 100%;">
            <el-option
                v-for="category in categories"
                :key="category"
                :label="category"
                :value="category"
            />
          </el-select>
        </el-form-item>-->
        <el-form-item label="售价" prop="price">
           <el-input-number
            v-model="productForm.price"
            :precision="2"
            :min="0"
            :max="999999"
            style="width: 100%"
          />
        </el-form-item>
<!--        <el-form-item label="拿货价" prop="price1">
          <el-input-number
              v-model="productForm.price1"
              :precision="2"
              :min="0"
              :max="999999"
              style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="批发价" prop="price2">
          <el-input-number
              v-model="productForm.price2"
              :precision="2"
              :min="0"
              :max="999999"
              style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="打包价" prop="price3">
          <el-input-number
              v-model="productForm.price3"
              :precision="2"
              :min="0"
              :max="999999"
              style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="代发价" prop="price4">
          <el-input-number
              v-model="productForm.price4"
              :precision="2"
              :min="0"
              :max="999999"
              style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="屏蔽商品描述价格" prop="status">
          <el-radio-group v-model="productForm.status">
            <el-radio label="1">是</el-radio>
            <el-radio label="0">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="提取商品描述价格" prop="status">
          <el-radio-group v-model="productForm.status">
            <el-radio label="1">是</el-radio>
            <el-radio label="0">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="屏蔽联系人方式/微信号" prop="status">
          <el-radio-group v-model="productForm.status">
            <el-radio label="1">固定值</el-radio>
            <el-radio label="0">包邮</el-radio>
            <el-radio label="0">根据买家距离估算</el-radio>
          </el-radio-group>
        </el-form-item>-->
         <el-form-item label="库存" prop="inventory">
          <el-input-number
            v-model="productForm.inventory"
            :min="0"
            :max="999999"
            style="width: 100%;"
          />
        </el-form-item>
        <el-form-item label="重量/kg" prop="weight">
          <el-input-number
            v-model="productForm.weight"
            :min="0"
            :max="999999"
            style="width: 100%;"
          />
        </el-form-item>
<!--        <el-form-item label="商品详细图" prop="imageUrl">
          <el-upload
            class="product-image-uploader"
            :auto-upload="false"
            :show-file-list="false"
            :on-change="handleImageChange"
            :http-request="customUpload"
          >
            <img
              v-if="productForm.imageUrl"
              :src="productForm.imageUrl"
              class="uploaded-image"
            />
            <el-icon v-else class="image-uploader-icon"><Plus /></el-icon>
          </el-upload>
          <div class="upload-tip">
            <span>支持JPG、PNG格式，建议尺寸800x800px，最大不超过2MB</span>
          </div>
        </el-form-item>-->
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="productDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitProductForm">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 状态变更原因弹窗 -->
    <el-dialog
      v-model="statusDialogVisible"
      :title="statusChangeForm.newStatus === '上架' ? '商品上架' : '商品下架'"
      width="500px"
    >
      <el-form
        ref="statusFormRef"
        :model="statusChangeForm"
        :rules="statusRules"
        label-width="120px"
      >
        <el-form-item label="商家信息">
          <span
            >{{ statusChangeForm.merchantId }} -
            {{ statusChangeForm.merchantName }}</span
          >
        </el-form-item>
        <el-form-item label="商品名称">
          <span>{{ statusChangeForm.name }}</span>
        </el-form-item>
        <!-- 修改状态变更对话框中的状态显示逻辑 -->
        <el-form-item label="当前状态">
          <el-tag :type="statusChangeForm.currentStatus === '1' ? 'success' : 'info'">
            {{ getStatusLabel(Number(statusChangeForm.currentStatus)) }}
          </el-tag>
        </el-form-item>
        <el-form-item label="变更为">
          <el-tag :type="statusChangeForm.newStatus === '1' ? 'success' : 'info'">
            {{ getStatusLabel(Number(statusChangeForm.newStatus)) }}
          </el-tag>
        </el-form-item>
        <el-form-item label="变更原因" prop="reason">
          <el-input
            v-model="statusChangeForm.reason"
            type="textarea"
            :rows="4"
            :placeholder="`请输入${
              statusChangeForm.newStatus === '1' ? '上架' : '下架'
            }原因`"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="statusDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitStatusChange">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 商品分类对话框 -->
    <el-dialog
      v-model="categoryDialogVisible"
      title="商品分类"
      width="500px"
      center
    >
      <el-form :model="categoryForm" label-width="80px">
        <el-form-item label="商品信息">
          <span>{{ categoryForm.productName }}</span>
        </el-form-item>
        <el-form-item label="商品分类">
          <div class="category-fields-container">
            <div
              v-for="(category, index) in categoryForm.newCategories"
              :key="index"
              class="category-field-item"
            >
              <el-input
                v-model="category.value"
                placeholder="请输入分类名称"
                size="small"
                style="width: 150px;"
              />
              <el-button
                type="danger"
                size="small"
                @click="handleRemoveCategory(index)"
                :disabled="categoryForm.newCategories.length <= 1"
              >
                - 删除
              </el-button>
            </div>
            <el-button
              type="primary"
              size="small"
              @click="handleAddCategory"
              class="add-category-btn"
            >
              + 添加分类
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="categoryDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitCategory">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { ref, reactive, onMounted, nextTick } from "vue";
import { useRouter, useRoute } from 'vue-router';
import axios from '@/utils/request';
import {
  getProductList,
  addProduct,
  updateProduct,
  updateProductStatus, deleteProduct, upLoadImg, getCategoryTree, getProductDetail,
} from "@/api";
import { ElMessage, ElMessageBox } from "element-plus";
import { Plus } from "@element-plus/icons-vue";
const route = useRoute();
const searchForm = reactive({
  keyword: "",
  category: "",
  status: "",
});
// 分页参数
const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const productList = ref([]);
const categories = ref([]);
// 新增状态映射常量
const STATUS_MAP = {
  0: { label: '下架', tagType: 'info' },
  1: { label: '上架', tagType: 'success' },
  2: { label: '售罄', tagType: 'danger' }
};
// 获取状态标签文本
function getStatusLabel(status) {
  return STATUS_MAP[status]?.label || '未知';
}
// 获取状态标签类型
function getStatusTagType(status) {
  return STATUS_MAP[status]?.tagType || 'info';
}
// 商品表单对话框
const productDialogVisible = ref(false);
const productFormRef = ref(null);
const isEdit = ref(false);
const productForm = reactive({
  id: "",
  name: "",
  imageList: [],
  imageUrls: [],
  category: [],
  price: 0,
  stock: 0,
  sales: 0,
  status: "上架",
  isHot: false,
  isNew: false,
  isRecommend: false,
  imageUrl: "",
  description: "",
  merchantId: "",
  inventory: "",
  barcode: "",
  productCode: "",
  weight: "",
});

// 状态变更对话框
const statusDialogVisible = ref(false);
const statusFormRef = ref(null);
const statusChangeForm = reactive({
  id: "",
  name: "",
  currentStatus: "",
  newStatus: "",
  reason: "",
  merchantId: "",
  merchantName: "",
});

// 状态变更表单验证规则
const statusRules = {
  reason: [
    { required: true, message: "请输入状态变更原因", trigger: "blur" },
    { min: 5, message: "原因描述不能少于5个字符", trigger: "blur" },
  ],
};
// 图片删除处理
const handleImageRemove = (file, fileList) => {
  productForm.imageList = fileList;
};

// 商品分类对话框
const categoryDialogVisible = ref(false);
const currentProduct = ref(null);
const categoryForm = reactive({
  productName: '',
  currentCategories: '',
  newCategories: []
});
// 图片列表验证
const validateImageList = (rule, value, callback) => {
  if (!value || value.length === 0) {
    callback(new Error('请上传商品图片'));
  } else {
    callback();
  }
};
// 商品表单验证规则
const productRules = {
  name: [
    { required: true, message: "请输入商品名称", trigger: "blur" },
    { min: 2, max: 50, message: "长度在 2 到 50 个字符", trigger: "blur" },
  ],
  // category: [{ required: true, message: "请选择商品分类", trigger: "change" }],
  price: [
    { required: true, message: "请输入商品价格", trigger: "blur" },
    { type: "number", min: 0.01, message: "价格必须大于0", trigger: "blur" },
  ],
  imageList: [{ required: true, validator: validateImageList, trigger: "change" }],
  description: [{ required: true, message: "请输入商品描述", trigger: "blur" }],
};



// 上传相关配置
const uploadHeaders = reactive({
  // 如果需要设置授权token等信息
  // Authorization: 'Bearer ' + localStorage.getItem('token')
});
// 图片选择处理
const handleImageChange = (file, fileList) => {
  const isJPG = file.raw.type === "image/jpeg";
  const isPNG = file.raw.type === "image/png";
  const isLt2M = file.raw.size / 1024 / 1024 < 2;

  if (!isJPG && !isPNG) {
    ElMessage.error("只能上传JPG或PNG格式的图片!");
    return;
  }

  if (!isLt2M) {
    ElMessage.error("图片大小不能超过2MB!");
    return;
  }

  // 更新文件列表
  productForm.imageList = fileList;

  // 手动触发上传
  customUpload({ file: file.raw });
  return true;
};

// 图片上传处理
const handleImageUpload = (file) => {
  const isJPG = file.raw.type === "image/jpeg";
  const isPNG = file.raw.type === "image/png";
  const isLt2M = file.raw.size / 1024 / 1024 < 2;

  if (!isJPG && !isPNG) {
    ElMessage.error("只能上传JPG或PNG格式的图片!");
    return false;
  }

  if (!isLt2M) {
    ElMessage.error("图片大小不能超过2MB!");
    return false;
  }

  // 添加到图片列表中（带本地预览）
  const reader = new FileReader();
  reader.onload = (e) => {
    productForm.imageList.push({
      name: file.name,
      url: e.target.result, // 本地预览URL
      raw: file.raw // 保留原始文件用于上传
    });
  };
  reader.readAsDataURL(file.raw);
  customUpload({ file: file.raw });
  return true;
};

// 删除图片
const removeImage = (index) => {
  // 从预览列表中删除
  productForm.imageList.splice(index, 1);
  // 从路径列表中删除
  productForm.imageUrls.splice(index, 1);
};

// 修改自定义上传方法
const customUpload = async (options) => {
  // 这里可以实现实际的图片上传逻辑
  // 目前使用模拟方式
  console.log("执行图片上传逻辑");
  const formData = new FormData();
  formData.append("file", options.file);
  formData.append("path", "/images//avatar");
  formData.append("fileType", "images/avatar");

  try {
    // 调用upLoadImg接口
    const response = await upLoadImg(formData);

    // 检查response是否存在
    if (!response) {
      const errorMessage = '服务器无响应';
      ElMessage.error('图片上传失败: ' + errorMessage);
      options.onError(new Error(errorMessage));
      return Promise.reject(new Error(errorMessage));
    }

    if (response.data && response.data.code === 200) {
      console.log('上传成功:', response);
      const imageData = response.data.data;
      productForm.imageUrls.push(imageData.filePath);
      // 显示成功消息
      ElMessage.success("图片上传成功");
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
    ElMessage.error('图片上传失败: ' + errorMessage);
    options.onError(new Error(errorMessage));
    return Promise.reject(error);
  }
};

// 自定义上传方法
/*const customUpload = async (options) => {
  try {
    // 模拟上传请求
    setTimeout(() => {
      // 模拟服务器返回的图片URL
      const mockUrl = URL.createObjectURL(options.file);

      // 更新图片列表中的URL
      const index = productForm.imageList.findIndex(item =>
          item.name === options.file.name || !item.url
      );

      if (index !== -1) {
        productForm.imageList[index].url = mockUrl;
      }

      ElMessage.success("图片上传成功");
    }, 500);
  } catch (error) {
    console.error("上传图片失败", error);
    ElMessage.error("上传图片失败");
  }
};*/

// 获取商品列表
const fetchProductList = async () => {
   loading.value = true
  try {
    const res = await getProductList({
      page: currentPage.value,
      size: pageSize.value, // 修正: limit -> size
      keyword: searchForm.keyword,
      status: searchForm.status
    })
		console.log('商品列表：', res)

    if (res.data && res.data.code === 200) {
      var datList = res.data.data.items;
      // 为每个商品对象处理分类名称，转换为逗号分隔的字符串
      // 根据用户提供的格式: [{"id": 27, "name": "~1"}, {"id": 28, "name": "~2"}, {"id": 32, "name": "1"}]
      for (let i = 0; i < datList.length; i++) {
        const categoryObj = datList[i].categoryList;
        // 初始化category属性为空字符串
        datList[i].categoryVal = '';
        try {
          // 尝试解析JSON字符串格式的categoryObj
          let categoryList = [];
          if (typeof categoryObj === 'string') {
            // 如果是字符串，尝试作为JSON解析
            categoryList = JSON.parse(categoryObj);
          } else if (Array.isArray(categoryObj)) {
            // 如果已经是数组，直接使用
            categoryList = categoryObj;
          }

          // 检查解析后的是否为数组
          if (Array.isArray(categoryList)) {
            // 提取所有分类对象中的name属性并以逗号分隔
            const categoryNames = [];
            for (let j = 0; j < categoryList.length; j++) {
              const cat = categoryList[j];
              if (cat && cat.name) {
                categoryNames.push(cat.name);
              }
            }
            // 将提取的name值用逗号连接
            datList[i].categoryVal = categoryNames.join(',');
            datList[i].categoryList = categoryList;
          }
        } catch (error) {
          console.error('解析分类信息失败:', error);
          datList[i].categoryVal = ''; // 解析失败时设为空字符串
        }
      }
      productList.value = datList
      total.value = res.data.data.total

      // 更新分类列表
      if (res.data.categories && res.data.categories.length > 0) {
        categories.value = res.data.categories
      }
    } else {
      ElMessage.error(res.message || '获取商品列表失败')
    }
  } catch (error) {
    console.error('获取商品列表失败', error)
    ElMessage.error('获取商品列表失败')
  } finally {
    loading.value = false
  }
};

// 搜索
const handleSearch = () => {
  currentPage.value = 1;
  fetchProductList();
};

// 重置搜索
const resetSearch = () => {
  searchForm.keyword = "";
  searchForm.category = "";
  searchForm.status = "";
  currentPage.value = 1;
  fetchProductList();
};

// 页码变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage;
  fetchProductList();
};

// 每页条数变化
const handleSizeChange = (newSize) => {
  pageSize.value = newSize;
  currentPage.value = 1;
  fetchProductList();
};

// 添加商品
const handleAddProduct = () => {
  isEdit.value = false;
  // 重置表单
  Object.keys(productForm).forEach((key) => {
    if (key === "price" || key === "stock" || key === "sales") {
      productForm[key] = 0;
    } else if (key === "status") {
      productForm[key] = "上架";
    } else if (key === "isHot" || key === "isNew" || key === "isRecommend") {
      productForm[key] = false;
    } else {
      productForm[key] = "";
    }
  });
  productDialogVisible.value = true;
  // 在下一个事件循环重置表单验证状态
  nextTick(() => {
    productFormRef.value?.resetFields();
  });
};

// 编辑商品
// 修改 handleEdit 函数
const handleEdit = (row) => {
  isEdit.value = true;
  console.log('编辑按钮传入的row参数完整结构:', row);

  // 设置表单数据
  productForm.id = row.id || "";
  productForm.name = row.name || "";
  productForm.price = parseFloat(row.price) || 0;
  productForm.stock = parseInt(row.stock) || 0;
  productForm.sales = parseInt(row.sales) || 0;
  productForm.status = String(row.status) || "1";
  productForm.isHot = row.isHot || false;
  productForm.isNew = row.isNew || false;
  productForm.isRecommend = row.isRecommend || false;
  productForm.description = row.description || "";
  productForm.merchantId = row.merchantId || "";
  productForm.merchantName = row.merchantName || "";
  productForm.inventory = row.inventory || "";
  productForm.barcode = row.barcode || "";
  productForm.productCode = row.productCode || "";
  productForm.weight = row.weight || "";

  // 处理图片回显 - 完善后的逻辑
  productForm.imageList = [];
  productForm.imageUrls = [];

  // 处理直接的图片数组
  if (row.imageList && Array.isArray(row.imageList)) {
    productForm.imageList = row.imageList.map((url, index) => ({
      name: `image_${index}`,
      url: processImageUrl(url)
    }));
    productForm.imageUrls = [...row.imageList]; // 保存原始路径
  }
  // 处理JSON字符串格式的图片数组
  else if (row.imageList && typeof row.imageList === 'string') {
    try {
      const parsed = JSON.parse(row.imageList);
      if (Array.isArray(parsed)) {
        productForm.imageList = parsed.map((url, index) => ({
          name: `image_${index}`,
          url: processImageUrl(url)
        }));
        productForm.imageUrls = [...parsed]; // 保存原始路径
      } else if (typeof parsed === 'string') {
        // 如果解析后还是字符串，直接使用
        productForm.imageList = [{
          name: 'image.jpg',
          url: processImageUrl(parsed)
        }];
        productForm.imageUrls = [parsed];
      }
    } catch (e) {
      // 如果不是JSON格式，直接作为URL处理
      productForm.imageList = [{
        name: 'image.jpg',
        url: processImageUrl(row.imageList)
      }];
      productForm.imageUrls = [row.imageList];
    }
  }
  // 处理单个图片URL
  else if (row.imageUrl) {
    productForm.imageList = [{
      name: 'image.jpg',
      url: processImageUrl(row.imageUrl)
    }];
    productForm.imageUrls = [row.imageUrl];
  }

  // 获取分类列表并回显分类数据
  getCateageryList(row.createUserId).then(() => {
    // 在分类数据加载完成后处理分类回显
    productForm.category = [];
    if (row.categoryList && Array.isArray(row.categoryList)) {
      // 遍历 categoryList 数组，查找匹配的分类 ID
      row.categoryList.forEach(categoryItem => {
        // 在 categories 中查找匹配的分类
        const matchedCategory = categories.value.find(cat =>
            cat.categoryName === categoryItem.name || cat.name === categoryItem.name
        );
        if (matchedCategory) {
          productForm.category.push(matchedCategory.id);
        }
      });
    }
  });

  // 显示对话框
  productDialogVisible.value = true;

  // 重置表单验证状态
  nextTick(() => {
    if (productFormRef.value) {
      productFormRef.value.clearValidate();
    }
  });
};

const getCateageryList = async (userId) => {
  const  res = await getCategoryTree(userId);
  console.log("分类数据列表："+res)
  if(res.data && res.data.code === 200){
    // categories.value = res.data.data;
    categories.value = flattenTreeData(res.data.data);
  }
};
const flattenTreeData = (data, level = 0) => {
  const result = [];
  const prefix = '　'.repeat(level); // 使用全角空格作为前缀

  data.forEach(item => {
    result.push({
      id: item.id,
      name: level > 0 ? `${prefix}├─ ${item.categoryName || item.name}` : (item.categoryName || item.name),
      categoryName: item.categoryName || item.name
    });

    if (item.children && item.children.length > 0) {
      result.push(...flattenTreeData(item.children, level + 1));
    }
  });

  return result;
};
// 图片URL处理函数
const processImageUrl = (url) => {
  if (!url) return '';

  // 如果已经是完整URL，直接返回
  if (url.startsWith('http')) {
    return url;
  }

  // 处理相对路径
  let processedUrl = url;

  // 替换路径
  if (processedUrl.includes('/uploads/images/avatar/')) {
    processedUrl = processedUrl.replace('/uploads/images/avatar/', '/files/images/');
  }

  // 添加基础URL
  if (!processedUrl.startsWith('http')) {
    // 确保路径以/开头
    if (!processedUrl.startsWith('/')) {
      processedUrl = '/' + processedUrl;
    }
    console.log(axios.defaults.baseURL)
    processedUrl = axios.defaults.baseURL + processedUrl;
  }

  return processedUrl;
};



// 提交商品表单
const submitProductForm = async () => {
  if (!productFormRef.value) return;
  await productFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        // 准备提交数据
        const submitData = { ...productForm };
        // 处理多选分类数据
        if (productForm.category && productForm.category.length > 0) {
          // 将选中的分类ID转换为包含id和name的对象数组，然后转换为JSON字符串
          const categoryList = productForm.category.map(catId => {
            const category = categories.value.find(cat => cat.id === catId);
            return category ? { id: category.id, name: category.categoryName || category.name } : null;
          }).filter(item => item !== null);

          // 转换为JSON字符串
          submitData.categoryList = JSON.stringify(categoryList);
          // 同时保留原来的逗号分隔格式，以防后端也需要
          const categoryNames = categoryList.map(item => item.name);
          submitData.categoryVal = categoryNames.join(',');
        } else {
          submitData.categoryList = '[]'; // 空数组的JSON字符串
          submitData.categoryVal = '';
        }
        submitData.category = submitData.categoryList || '';
        if (productForm.imageUrls && productForm.imageUrls.length > 0) {
          submitData.imageList = [...productForm.imageUrls];
          submitData.imageUrl = productForm.imageUrls[0]; // 兼容单图字段
        } else {
          submitData.imageList = [];
          submitData.imageUrl = "";
        }
        submitData.productId = productForm.id;

        if (isEdit.value) {
          // 编辑商品
          console.log('编辑的表单==>', submitData)
          const res = await updateProduct(submitData);
          if (res.data && res.data.code === 200) {
            ElMessage.success("商品更新成功");
            productDialogVisible.value = false;
            fetchProductList(); // 刷新列表
          } else {
            ElMessage.error(res.message || "更新商品失败");
          }
        } else {
          // 添加商品
          const res = await addProduct(submitData);
          // 【响应层级修复】addProduct → POST /admin/product/add（api/index.js:264 直接 return request(...)），
          // utils/request.js:91 返回完整 axios response，业务码在 res.data.code（同上方 updateProduct 分支的读数）；
          // 原先错读 res.code，恒 undefined → 即便新增成功也恒走 else 弹"添加商品失败"。
          // 注：/admin/product/add 在 _backend_routes.txt 中不存在（商品写入只有 PUT /admin/product/update），
          // URL 层面问题属 src/api 职责，本次不碰，仅修正响应层级。
          if (res.data && res.data.code === 200) {
            ElMessage.success("商品添加成功");
            productDialogVisible.value = false;
            fetchProductList(); // 刷新列表
          } else {
            ElMessage.error(res.data?.message || "添加商品失败");
          }
        }
      } catch (error) {
        console.error("保存商品失败", error);
        ElMessage.error("保存商品失败");
      }
    }
  });
};

// 转换处理后的URL回原始路径
const convertToOriginalPath = (processedUrl) => {
  if (!processedUrl) return '';

  // 如果是本地预览的base64图片，返回原URL
  if (processedUrl.startsWith('data:image')) {
    return processedUrl;
  }

  // 移除基础URL部分
  let originalPath = processedUrl.replace(axios.defaults.baseURL, '');

  // 替换路径
  if (originalPath.includes('/files/images/')) {
    originalPath = originalPath.replace('/files/images/', '/uploads/images/avatar/');
  }

  // 确保路径以/开头
  if (!originalPath.startsWith('/')) {
    originalPath = '/' + originalPath;
  }

  return originalPath;
};

// 删除商品
const handleDelete = (row) => {
  ElMessageBox.confirm(`确定要删除商品"${row.name}"吗？`, "提示", {
    confirmButtonText: "确定",
    cancelButtonText: "取消",
    type: "warning",
  })
    .then(async () => {
      try {
        // 在实际环境中使用以下代码调用API
        const res = await deleteProduct(row.id)
        if (res.data && res.data.code === 200) {
          ElMessage.success('删除成功')
          fetchProductList() // 刷新列表
        } else {
          ElMessage.error(res.message || '删除失败')
        }
      } catch (error) {
        console.error("删除商品失败", error);
        ElMessage.error("删除商品失败");
      }
    })
    .catch(() => {
      // 用户取消删除操作
    });
};

// 商品上下架
const handleStatusChange = (row) => {
  // 根据当前状态确定新状态
  let newStatus;
  if (row.status === 1) {
    // 当前是上架状态，改为下架
    newStatus = "0";
  } else {
    // 当前是下架或售罄状态，改为上架
    newStatus = "1";
  }
  // 设置状态变更表单数据
  statusChangeForm.id = row.id;
  statusChangeForm.name = row.name;
  statusChangeForm.currentStatus = String(row.status);
  statusChangeForm.newStatus = newStatus;
  statusChangeForm.reason = "";
  statusChangeForm.merchantId = row.merchantId;
  statusChangeForm.merchantName = row.merchantName;

  // 显示原因输入对话框
  statusDialogVisible.value = true;

  // 重置表单验证状态
  nextTick(() => {
    statusFormRef.value?.clearValidate();
  });
};

// 提交状态变更
const submitStatusChange = async () => {
  if (!statusFormRef.value) return;

  await statusFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        console.log("提交状态变更", statusChangeForm)
        const res = await updateProductStatus({
          productId: statusChangeForm.id,
          status: statusChangeForm.newStatus,
          statusReason: statusChangeForm.reason,
        });

        if (res.data.code === 200) {
          // 更新本地列表数据
          const index = productList.value.findIndex(
            (item) => item.id === statusChangeForm.id
          );
          if (index !== -1) {
            productList.value[index].status = statusChangeForm.newStatus;
          }
          const actionText =
            statusChangeForm.newStatus === "上架" ? "上架" : "下架";
          ElMessage.success(`商品${actionText}成功`);
          statusDialogVisible.value = false;
          fetchProductList();
        } else {
          const actionText =
            statusChangeForm.newStatus === "上架" ? "上架" : "下架";
          ElMessage.error(res.message || `${actionText}失败`);
        }
      } catch (error) {
        console.error("商品状态变更失败", error);
        ElMessage.error("商品状态变更失败");
      }
    }
  });
};

// 打开商品分类对话框
const handleCategory = (row) => {
  currentProduct.value = row;
  categoryForm.productName = row.name;
  categoryForm.currentCategories = row.categoryVal || '';
  // 如果已有分类，拆分并显示为对象形式
  if (categoryForm.currentCategories) {
    categoryForm.newCategories = categoryForm.currentCategories.split(',')
        .map(cat => ({ value: cat.trim() }));
  } else {
    // 如果没有分类，至少添加一个输入框
    categoryForm.newCategories = [{ value: '' }];
  }
  categoryDialogVisible.value = true;
};

// 添加分类输入框
const handleAddCategory = () => {
  categoryForm.newCategories.push({ value: '' });
};

// 移除分类输入框
const handleRemoveCategory = (index) => {
  if (categoryForm.newCategories.length > 1) {
    categoryForm.newCategories.splice(index, 1);
  }
};

// 提交分类更改
const submitCategory = async () => {
  try {
    // 过滤空值并将分类对象数组转换为逗号分隔的字符串
    const categoryStr = categoryForm.newCategories
        .map(cat => cat.value.trim())
        .filter(cat => cat !== '')
        .join(',');

    // 模拟更新商品分类的API调用
    // 实际项目中应替换为真实的API调用
    // await updateProduct({
    //   id: currentProduct.value.id,
    //   categoryVal: categoryStr
    // });

    // 更新本地数据
    const productIndex = productList.value.findIndex(p => p.id === currentProduct.value.id);
    if (productIndex !== -1) {
      productList.value[productIndex].categoryVal = categoryStr;
    }

    ElMessage.success('商品分类更新成功');
    categoryDialogVisible.value = false;
  } catch (error) {
    ElMessage.error('商品分类更新失败');
    console.error('更新商品分类失败:', error);
  }
};


onMounted(async () => {
  const qId = route?.query?.id || route?.query?.productId || '';
  if (qId) {
    searchForm.keyword = String(qId);
    setTimeout(async () => {
      try {
        const res = await getProductDetail(qId);
        const row = (res && res.data && (res.data.data || res.data)) || res;
        if (row && row.id) {
          handleEdit(row);
        }
      } catch (e) {
        // 详情不存在，保留搜索结果列表让用户查看
      }
    }, 300);
  }
  fetchProductList();
});
</script>

<style lang="scss" scoped>
.product-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }

  .dialog-footer {
    display: flex;
    justify-content: flex-end;
  }

  .image-preview {
    margin-top: 5px;
  }

  .product-image-uploader {
    border: 1px dashed #d9d9d9;
    border-radius: 6px;
    cursor: pointer;
    position: relative;
    overflow: hidden;
    transition: border-color 0.3s;
    width: 180px;
    height: 180px;
    display: flex;
    justify-content: center;
    align-items: center;

    &:hover {
      border-color: #409eff;
    }
  }

  .image-uploader-icon {
    font-size: 28px;
    color: #8c939d;
    width: 180px;
    height: 180px;
    display: flex;
    justify-content: center;
    align-items: center;
  }

  .uploaded-image {
    width: 178px;
    height: 178px;
    display: block;
    object-fit: cover;
  }

  .upload-tip {
    color: #606266;
    font-size: 12px;
    margin-top: 8px;
  }
}

/* 推荐补充 BEM 命名规范示例 */
.product-image-uploader {
  border: 1px dashed #d9d9d9;
  border-radius: 6px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: border-color 0.3s;
  width: 120px;
  height: 120px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  margin-bottom: 10px;

  &:hover {
    border-color: #409eff;
  }

  .upload-text {
    font-size: 12px;
    color: #606266;
    margin-top: 5px;
  }
}

.image-preview-container {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 10px;
}

.image-preview-item {
  position: relative;
  width: 120px;
  height: 120px;

  .preview-image {
    width: 100%;
    height: 100%;
    border-radius: 4px;
  }

  .remove-button {
    position: absolute;
    top: -8px;
    right: -8px;
    width: 20px;
    height: 20px;
    min-width: 20px;
    padding: 0;
  }
}

</style>