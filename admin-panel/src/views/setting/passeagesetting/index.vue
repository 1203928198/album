<template>
  <div class="passeagesetting-container">
    <el-card class="passeagesetting-card">
      <template #header>
        <div class="card-header">
          <span>短信配置</span>
        </div>
      </template>

      <el-tabs type="card" v-model="activeTab">
        <el-tab-pane
          v-for="tab in tabs"
          :key="tab.scene"
          :label="tab.label"
          :name="tab.scene"
        >
          <el-form
            :model="formMap[tab.scene]"
            :rules="rules"
            ref="formRefs"
            label-width="120px"
            class="sms-form"
          >
            <el-form-item label="场景标识">
              <el-tag type="info">{{ tab.scene }}</el-tag>
            </el-form-item>

            <el-form-item label="模板ID" prop="templateId">
              <!-- v-model="formMap[tab.scene].templateId" -->
              <el-input
                v-model="formMap[tab.scene].templateId"
                placeholder="请输入模板ID"
                clearable
              />
            </el-form-item>

            <el-form-item label="模板内容" prop="content">
              <el-input
                type="textarea"
                :rows="3"
                v-model="formMap[tab.scene].content"
                placeholder="请输入模板内容"
                resize="none"
              />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="handleSubmit(tab.scene)"
                >保存</el-button
              >
              <el-button @click="handleReset(tab.scene)">重置</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>

      <div class="sms-tips">
        <h4>短信模板提示：</h4>
        <ul>
          <li>使用$(code)表示验证码变量</li>
          <li>使用$(money)表示金额变量</li>
          <li>使用$(trade_no)表示订单号变量</li>
          <li>模板内容需包含必要的变量标识</li>
        </ul>
      </div>
    </el-card>
  </div>
</template>

<script>
import { reactive } from "vue";
export default {
  name: "PasseageSetting",
  data() {
    return {
      activeTab: "scene_verify_success",
      tabs: [
        {
          scene: "scene_verify_success",
          label: "商家场景审核通过通知",
          defaultContent: "尊敬的商家，您的场景认证已通过!感谢您的支持与信任。",
        },
        {
          scene: "forget",
          label: "找回密码",
          defaultContent:
            "验证码$(code)，您正在进行身份验证，打死不要告诉别人哦!",
        },
        {
          scene: "forget_nfjdf",
          label: "测试",
          defaultContent:
            "验证码$(code)，您正在进行身份验证，打死不要告诉别人哦!",
        },
        // 其他tab配置...
      ],
      formMap: {},
      rules: {
        templateId: [
          { required: true, message: "请输入模板ID", trigger: "blur" },
        ],
        content: [
          { required: true, message: "请输入模板内容", trigger: "blur" },
        ],
      },
    };
  },
  created() {
    this.initForms();
  },
  methods: {
    initForms() {
      this.tabs.forEach((tab) => {
        this.formMap[tab.scene] = {
          templateId: "",
          content: tab.defaultContent,
        };
        /*  this.$set(this.formMap, tab.scene, {
          templateId: "",
          content: tab.defaultContent,
        }); */
      });
    },
    handleSubmit(scene) {
      this.$refs.formRefs[
        this.tabs.findIndex((t) => t.scene === scene)
      ].validate((valid) => {
        if (valid) {
          this.$message.success("保存成功");
          // 这里可以调用API保存配置
        }
      });
    },
    handleReset(scene) {
      this.$refs.formRefs[
        this.tabs.findIndex((t) => t.scene === scene)
      ].resetFields();
      this.formMap[scene].content = this.tabs.find(
        (t) => t.scene === scene
      ).defaultContent;
    },
  },
};
</script>

<style lang="scss" scoped>
.sms-container {
  padding: 20px;

  .sms-card {
    max-width: 900px;
    margin: 0 auto;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .sms-form {
      margin-bottom: 20px;
    }

    .sms-tips {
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