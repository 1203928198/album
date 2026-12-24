<template>
  <div class="official-website">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>官网设置</span>
          <!--
            【2026-10-30 需求：取消自动保存，改为手动保存】
            改动前：本页没有可见的保存按钮（原按钮被注释掉），所有改动都靠表单控件的 @change 触发即时保存。
            改动后：右上角提供「保存设置」按钮，统一保存全部配置项；下方各表单控件不再自动保存。
            保存中点 loading 并禁用重复点击，避免一次编辑触发多条并发写请求。
          -->
          <div class="card-header-actions">
            <el-button @click="refreshList">刷新</el-button>
            <el-button type="primary" :loading="saving" @click="handleSave">保存设置</el-button>
          </div>
        </div>
      </template>

      <!--
        【2026-10-30 需求：取消自动保存，改为手动保存】
        改动前：每个 el-input / el-radio-group 都挂了 @change="saveSettings([...])"，
        失焦或切换选项就立刻写库（等于"边填边存"，误改无法撤回，也会产生大量写请求）。
        改动后：全部移除 @change，编辑只改本地 websiteObject，点右上角「保存设置」才一次性提交。
        副作用（预期）：编辑后不点保存即刷新/离开页面，改动会丢失（与 payment-config 等页面口径一致）。
      -->
      <el-form label-position="top" label-width="auto" :model="websiteObject" style="max-width: 600px">
        <el-form-item label="网站名称">
          <el-input
              v-model="websiteObject.name"
              placeholder="请输入网站名称">
          </el-input>
        </el-form-item>

        <el-form-item label="网站简称">
          <el-input
              v-model="websiteObject.abbreviation"
              placeholder="请输入网站简称">
          </el-input>
        </el-form-item>

        <!-- 网站LOGO上传 -->
        <el-form-item label="网站LOGO">
          <el-upload
              class="avatar-uploader"
              :auto-upload="true"
              :show-file-list="false"
              :on-success="handleLogoSuccess"
              :before-upload="beforeAvatarUpload"
              :http-request="customLogoUpload">
            <img v-if="websiteObject.logo" :src="websiteObject.logo" class="avatar" />
            <el-icon v-else class="avatar-uploader-icon">
              <Plus />
            </el-icon>
          </el-upload>
        </el-form-item>

        <!-- 浏览器小图标Favicon上传 -->
        <el-form-item label="浏览器小图标Favicon">
          <el-upload
              class="avatar-uploader"
              :auto-upload="true"
              :show-file-list="false"
              :on-success="handleFaviconSuccess"
              :before-upload="beforeAvatarUpload"
              :http-request="customFaviconUpload">
            <img v-if="websiteObject.favicon" :src="websiteObject.favicon" class="avatar" />
            <el-icon v-else class="avatar-uploader-icon">
              <Plus />
            </el-icon>
          </el-upload>
        </el-form-item>

        <el-form-item label="网站描述">
          <el-input
              v-model="websiteObject.describe"
              type="textarea"
              placeholder="请输入网站描述">
          </el-input>
        </el-form-item>

        <el-form-item label="关键词">
          <el-input
              v-model="websiteObject.keyword"
              type="text"
              placeholder="请输入关键词">
          </el-input>
        </el-form-item>

        <el-form-item label="站点开关">
          <el-radio-group v-model="websiteObject.isOpen">
            <el-radio value="open">开启</el-radio>
            <el-radio value="close">关闭</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="站点关闭提示">
          <el-input
              v-model="websiteObject.closeTips"
              type="text"
              placeholder="请输入站点关闭提示">
          </el-input>
        </el-form-item>

        <el-form-item label="版权所有">
          <el-input
              v-model="websiteObject.copyright"
              type="text"
              placeholder="请输入版权所有信息">
          </el-input>
        </el-form-item>

        <el-form-item label="ICP备案号">
          <el-input
              v-model="websiteObject.icp"
              type="text"
              placeholder="请输入ICP备案号">
          </el-input>
        </el-form-item>

        <el-form-item label="公安备案号">
          <el-input
              v-model="websiteObject.police"
              type="text"
              placeholder="请输入公安备案号">
          </el-input>
        </el-form-item>

        <el-form-item label="ICP经营许可证号">
          <el-input
              v-model="websiteObject.oprate"
              type="text"
              placeholder="请输入ICP经营许可证号">
          </el-input>
        </el-form-item>

        <el-form-item label="百度统计ID(32位)">
          <el-input
              v-model="websiteObject.statistics"
              type="text"
              placeholder="请输入百度统计ID">
          </el-input>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue';
import { ElMessage } from 'element-plus';
import {getSystemConfig, addSystemConfig, upLoadAvatar, upLoadImg} from '@/api';
import { Plus } from '@element-plus/icons-vue';

// 网站配置对象
const websiteObject = reactive({
  name: "", //网站名称
  abbreviation: "", //网站简称
  logo: "", //网站的logo
  favicon: "", //浏览器小图标
  describe: "", //网站的描述
  keyword: "", //关键词
  isOpen: "open", //站点开关
  closeTips: "", //站点关闭提示
  copyright: "", //版权所有
  icp: "", //icp备案号
  police: "", //公安备案号
  oprate: "", //经营许可证号
  statistics: "" //百度统计ID
});

// 【2026-10-30 新增｜取消自动保存、改为手动保存】保存中的状态：
// 用于「保存设置」按钮的 loading 与防重复点击（避免一次编辑被连续点击写成多条并发请求）。
const saving = ref(false);

// 查询网站配置
const fetchWebsiteConfig = () => {
  getSystemConfig(3).then(res => {
    if(res.data && res.data.code === 200) {
      if (res.data.data) {
        // 根据 configKey 分别赋值到对应的字段
        res.data.data.forEach(item => {
          switch(item.configKey) {
            case 'website_name':
              websiteObject.name = item.configValue || '';
              break;
            case 'website_abbreviation':
              websiteObject.abbreviation = item.configValue || '';
              break;
            case 'website_logo':
              websiteObject.logo = item.configValue || '';
              break;
            case 'website_favicon':
              websiteObject.favicon = item.configValue || '';
              break;
            case 'website_describe':
              websiteObject.describe = item.configValue || '';
              break;
            case 'website_keyword':
              websiteObject.keyword = item.configValue || '';
              break;
            case 'website_is_open':
              websiteObject.isOpen = item.configValue || 'open';
              break;
            case 'website_close_tips':
              websiteObject.closeTips = item.configValue || '';
              break;
            case 'website_copyright':
              websiteObject.copyright = item.configValue || '';
              break;
            case 'website_icp':
              websiteObject.icp = item.configValue || '';
              break;
            case 'website_police':
              websiteObject.police = item.configValue || '';
              break;
            case 'website_oprate':
              websiteObject.oprate = item.configValue || '';
              break;
            case 'website_statistics':
              websiteObject.statistics = item.configValue || '';
              break;
          }
        });
      }
    }
  }).catch(error => {
    console.error('获取网站配置失败:', error);
    ElMessage.error('获取网站配置失败');
  });
};

// 保存设置
//
// 【2026-10-30 需求：取消自动保存，改为手动保存】
// 改动前：saveSettings(specificKeys) 既被表单控件的 @change 逐个调用（按项保存），
//        也被图片上传成功回调调用；本页没有可见保存按钮，用户无法"改完确认再一起提交"。
// 改动后：只保留一个入口——右上角「保存设置」按钮（handleSave），一次性提交全部 13 项配置；
//        表单控件与上传回调都不再写库。因此这里移除了 specificKeys 分支（不再有按项保存的调用方），
//        并补充 saving 状态做按钮 loading + 防重复提交，成功/失败都给出明确提示。
// 副作用（预期）：编辑后未点保存即刷新/离开，改动会丢失；这是手动保存的既定行为，
//        与 payment-config 等页面保持一致。
// 官网配置在 system_config 表中的分组号。
//
// 【2026-10-30 修复｜保存成功但刷新无数据】
// 本页读取走 GET /admin/system-config/by-group/3（按分组查）。
// 后端 /batch-update 的规则是「按 config_key 存在则只更新 value，不存在则新增该行」，
// 因此新增分支里除 configKey/configValue 外的字段全靠前端提交。改动前这里只提交了
// configKey + configValue，没提交分组 → 新增出来的行 group_data 为 NULL →
// 页面按 group=3 永远查不到，表现就是「点了保存、提示成功、刷新后没有数据」。
// 修法：提交时带上 groupData（与其它设置页如 miniapp-config 的写法一致）与可读的 name，
// 保证「不存在则新增」的行落在官网分组、且在后台配置列表里可读。
const WEBSITE_CONFIG_GROUP = 3;

const buildSavePayload = () => ([
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_网站名称', configKey: 'website_name', configValue: websiteObject.name },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_网站简称', configKey: 'website_abbreviation', configValue: websiteObject.abbreviation },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_网站LOGO', configKey: 'website_logo', configValue: websiteObject.logo },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_浏览器小图标', configKey: 'website_favicon', configValue: websiteObject.favicon },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_网站描述', configKey: 'website_describe', configValue: websiteObject.describe },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_关键词', configKey: 'website_keyword', configValue: websiteObject.keyword },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_站点开关', configKey: 'website_is_open', configValue: websiteObject.isOpen },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_站点关闭提示', configKey: 'website_close_tips', configValue: websiteObject.closeTips },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_版权所有', configKey: 'website_copyright', configValue: websiteObject.copyright },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_ICP备案号', configKey: 'website_icp', configValue: websiteObject.icp },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_公安备案号', configKey: 'website_police', configValue: websiteObject.police },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_ICP经营许可证号', configKey: 'website_oprate', configValue: websiteObject.oprate },
  { groupData: WEBSITE_CONFIG_GROUP, name: '官网配置_百度统计ID', configKey: 'website_statistics', configValue: websiteObject.statistics }
]);

/**
 * 手动保存全部官网配置（唯一的写库入口）
 *
 * 说明：
 * - 已登录态下 admin 接口统一走 request 拦截器（token 等由全局处理），这里只管提交与提示；
 * - 成功判定：后端统一返回 { code, success, message }。HTTP 异常与 success===false 已在拦截器里
 *   reject 掉并弹过 toast，能走到下方即为成功；这里兼容个别不回 code 的接口，避免误报失败；
 * - 失败提示：拦截器已对 HTTP 错误（401/403/超时等）统一弹过提示，因此 catch 里只在
 *   「没有 response 的业务失败」时补一条提示，避免用户看到两条重复报错；
 * - 保存期间 saving=true，按钮进入 loading 并阻止重复点击，避免并发写导致后写的旧值覆盖新值。
 *
 * @returns {Promise<void>}
 */
const handleSave = async () => {
  if (saving.value) return;
  saving.value = true;
  try {
    const res = await addSystemConfig(buildSavePayload());
    const data = (res && res.data) || {};
    const success = data.code === 200 || data.success === true ||
      (data.code === undefined && data.success === undefined);
    if (success) {
      ElMessage.success('设置保存成功');
    } else {
      ElMessage.error('设置保存失败' + (data.message ? '：' + data.message : ''));
    }
  } catch (error) {
    // error.response 存在说明拦截器已经提示过（HTTP/网络层错误），不再重复弹
    if (!error || !error.response) {
      ElMessage.error('设置保存失败' + (error && error.message ? '：' + error.message : ''));
    }
  } finally {
    saving.value = false;
  }
};

// 处理LOGO上传成功
const handleLogoSuccess = async (response, uploadFile) => {
  console.log('上传响应:', response);

  // 添加对response对象的完整性检查
  if (!response) {
    ElMessage.error('上传响应为空');
    return;
  }

  // 检查response.data是否存在
  if (response.data && response.data.code === 200) {
    console.log('上传成功:', response.data.data);
    // 从返回数据中获取图片链接并赋值给website_logo字段
    websiteObject.logo = response.data.data.fileUrl || response.data.data.url || response.data.data;
    // 【2026-10-30 需求：取消自动保存】改动前这里上传成功即 saveSettings(['website_logo']) 直接写库；
    // 现在只更新本地预览，由用户点「保存设置」统一提交，因此提示要明确告诉用户"还需点保存"，
    // 否则会误以为已经生效（图片已上传到服务器，但网站配置里的 logo 地址还没更新）。
    ElMessage.success('LOGO上传成功，请点击右上角【保存设置】后生效');
  } else {
    ElMessage.error(response.data?.message || response.message || 'LOGO上传失败');
  }
};
// 在script setup中添加自定义上传函数
const customLogoUpload = async (options) => {
  console.log('上传LOGO:', options.file.name);

  // 创建FormData以匹配MultipartFile上传要求
  const formData = new FormData();
  formData.append("file", options.file);
  formData.append("path", "/images/");
  formData.append("fileType", "images/avatar");

  try {
    // 调用upLoadImg接口
    const response = await upLoadImg(formData);

    // 检查response是否存在
    if (!response) {
      const errorMessage = '服务器无响应';
      ElMessage.error('LOGO上传失败: ' + errorMessage);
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
    ElMessage.error('LOGO上传失败: ' + errorMessage);
    options.onError(new Error(errorMessage));
    return Promise.reject(error);
  }
};

// 在script setup中添加自定义Favicon上传函数
const customFaviconUpload = async (options) => {
  console.log('上传Favicon:', options.file.name);

  // 创建FormData以匹配MultipartFile上传要求
  const formData = new FormData();
  formData.append("file", options.file);
  formData.append("path", "/images/");
  formData.append("fileType", "images/favicon");

  try {
    // 调用upLoadImg接口
    const response = await upLoadImg(formData);

    // 检查response是否存在
    if (!response) {
      const errorMessage = '服务器无响应';
      ElMessage.error('Favicon上传失败: ' + errorMessage);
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
    ElMessage.error('Favicon上传失败: ' + errorMessage);
    options.onError(new Error(errorMessage));
    return Promise.reject(error);
  }
};

// 修改handleFaviconSuccess函数
const handleFaviconSuccess = async (response, uploadFile) => {
  console.log('Favicon上传响应:', response);

  // 添加对response对象的完整性检查
  if (!response) {
    ElMessage.error('Favicon上传响应为空');
    return;
  }

  // 检查response.data是否存在
  if (response.data && response.data.code === 200) {
    console.log('Favicon上传成功:', response.data.data);
    // 从返回数据中获取图片链接并赋值给website_favicon字段
    websiteObject.favicon = response.data.data.fileUrl || response.data.data.url || response.data.data;
    // 【2026-10-30 需求：取消自动保存】同上：只更新本地预览，不再自动写库，
    // 由用户点「保存设置」统一提交，提示里同步说明"还需点保存"。
    ElMessage.success('Favicon上传成功，请点击右上角【保存设置】后生效');
  } else {
    ElMessage.error(response.data?.message || response.message || 'Favicon上传失败');
  }
};

// 上传前检查
const beforeAvatarUpload = (rawFile) => {
  if (rawFile.type !== 'image/jpeg' && rawFile.type !== 'image/png') {
    ElMessage.error('头像图片必须是 JPG 或 PNG 格式!');
    return false;
  } else if (rawFile.size / 1024 / 1024 > 2) {
    ElMessage.error('头像图片大小不能超过 2MB!');
    return false;
  }
  return true;
};
//刷新方法
const refreshList = () => {
  fetchWebsiteConfig()
}
// 组件加载时初始化数据
onMounted(() => {
  fetchWebsiteConfig();
});
</script>

<style lang="scss" scoped>
.official-website {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  /* 【2026-10-30 新增】右上角操作区：刷新 + 保存设置 并排右对齐（间距用 gap，避免按钮贴在一起） */
  .card-header-actions {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .avatar-uploader .el-upload {
    border: 1px dashed var(--el-border-color);
    border-radius: 6px;
    cursor: pointer;
    position: relative;
    overflow: hidden;
    transition: var(--el-transition-duration-fast);
  }

  .avatar-uploader .el-upload:hover {
    border-color: var(--el-color-primary);
  }

  .el-icon.avatar-uploader-icon {
    font-size: 28px;
    color: #8c939d;
    width: 178px;
    height: 178px;
    text-align: center;
    border: 1px solid skyblue;
  }

  .avatar {
    width: 178px;
    height: 178px;
    display: block;
  }
}
</style>
