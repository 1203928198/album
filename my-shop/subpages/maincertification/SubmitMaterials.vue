<template>
  <view class="container gradient-bg2">
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
      <view class="nav-content">
        <view class="back-btn" @click="handleBack">
          <u-icon name="arrow-left" size="45"></u-icon>
        </view>
        <view class="nav-title">商户进件</view>
      </view>
    </view>

    <!-- 内容区域 -->
    <scroll-view
        scroll-y
        class="content"
        :scroll-with-animation="true"
        :enhanced="true"
        :show-scrollbar="false"
    >
      <!-- 商户类型选择 -->
      <view class="section">
        <view class="form-item" id="field-selectedType" :class="{'form-item-error': errorFields.selectedType}">
          <view class="form-label">商户类型
            <text class="required">*</text>
          </view>
          <view class="picker" @click="openTypeSelector">
            <text>{{
                selectedType
                    ? typeOptions.find((item) => item.value === selectedType).text
                    : "请选择商户类型"
              }}
            </text>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
      </view>

      <!-- 类型选择弹出层 -->
      <view class="custom-modal" v-if="isPopupOpen" @click="closeTypeSelector">
        <view class="custom-modal-content" @click.stop>
          <view class="custom-modal-header">
            <text class="custom-modal-title">选择商户类型</text>
            <text class="custom-modal-close" @click="closeTypeSelector">×</text>
          </view>
          <scroll-view scroll-y class="popup-content">
            <view
                class="popup-item"
                v-for="item in typeOptions"
                :key="item.value"
                :class="{ selected: item.value === selectedType }"
                @click="selectType(item.value)"
            >
              {{ item.text }}
            </view>
          </scroll-view>
        </view>
      </view>

      <!-- 编辑弹窗 -->
      <uni-popup ref="editPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
        <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
          <view class="picker-header">
            <text class="picker-cancel" @click="cancelEdit">取消</text>
            <text class="picker-title">{{ editDialogTitle }}</text>
            <text class="picker-confirm" @click="confirmEdit">确定</text>
          </view>
          <view class="edit-popup-body">
            <textarea
              class="edit-textarea"
              v-model="editDialogValue"
              :placeholder="'请输入' + editDialogTitle"
              maxlength="200"
              auto-height
            ></textarea>
          </view>
        </view>
      </uni-popup>

      <!-- 企业商户表单（企业和个体工商户共用） -->
      <template v-if="selectedType === 'enterprise' || selectedType === 'individual'">
        <!-- 营业执照信息 -->
        <view class="section-title">营业执照信息</view>
        <view class="section">
          <view class="form-item" id="field-licensePic" :class="{'form-item-error': errorFields.licensePic}">
            <view class="form-label">营业执照照片
              <text class="required">*</text>
            </view>
            <view class="photo-upload single-upload">
              <view class="upload-item">
                <view class="upload-box" @click="uploadBusinessLicense">
                  <image
                      v-if="licensePic"
                      :src="licensePic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="licensePic"
                      class="delete-icon"
                      @click.stop="deleteImage('license')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">营业执照</text>                  </view>
                </view>
              </view>
            </view>
          </view>
          <!-- 营业执照其他字段（上传图片解析后显示） -->
          <template v-if="showLicenseFields">
          <view class="form-item" id="field-regName" :class="{'form-item-error': errorFields.regName}" @click="showEditDialog('regName', '商户名称', formData.regName)">
            <view class="form-label">商户名称
              <text class="required">*</text>
            </view>
            <view class="form-input-marquee">
              <view class="marquee-wrapper" v-if="formData.regName">
                <text class="marquee-text" :class="{'marquee-animate': isTextLong(formData.regName, 15)}">{{ formData.regName }}</text>
              </view>
              <text v-else class="placeholder-text">请填写商户名称</text>
            </view>
          </view>
          <!-- 【已隐藏】场景类型 - 默认OFFLINE（线下） -->
          <view v-if="false" class="form-item" id="field-sceneType" :class="{'form-item-error': errorFields.sceneType}">
            <view class="form-label">场景类型
              <text class="required">*</text>
            </view>
            <picker mode="selector" :value="sceneTypeIndex" :range="sceneTypeOptions" @change="onSceneTypeChange">
              <view class="picker">
                <text :style="{ color: sceneTypeIndex >= 0 ? '#333' : '#999' }">{{ sceneTypeOptions[sceneTypeIndex] || '请选择场景类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <!-- 【已隐藏】小票名称 - 默认=商户简称 -->
          <view v-if="false" class="form-item" id="field-receiptName" :class="{'form-item-error': errorFields.receiptName}">
            <view class="form-label">小票名称
              <text class="required">*</text>
            </view>
          <input
              class="form-input"
              placeholder="请填写小票名称"
              v-model="formData.receiptName"
              @input="markTouched('touchedReceiptName')"
          />
          </view>
          <view class="form-item" id="field-entType" :class="{'form-item-error': errorFields.entType}">
            <view class="form-label">公司类型
              <text class="required">*</text>
            </view>
            <!-- 个体户时固定显示"个体工商户"，不可选择 -->
            <view v-if="selectedType === 'individual'" class="picker" style="color: #333;">
              <text>个体工商户</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
            <!-- 企业时可选择 -->
            <picker v-else mode="selector" :value="entTypeIndex" :range="entTypeOptions" @change="onEntTypeChange">
              <view class="picker">
                <text :style="{ color: entTypeIndex >= 0 ? '#333' : '#999' }">{{ entTypeOptions[entTypeIndex] || '请选择公司类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <!-- 【已隐藏】经营类型 - 默认实体经营 -->
          <view v-if="false" class="form-item" id="field-busiType" :class="{'form-item-error': errorFields.busiType}">
            <view class="form-label">经营类型
              <text class="required">*</text>
            </view>
            <picker mode="selector" :value="busiTypeIndex" :range="busiTypeOptions" @change="onBusiTypeChange">
              <view class="picker">
                <text :style="{ color: busiTypeIndex >= 0 ? '#333' : '#999' }">{{ busiTypeOptions[busiTypeIndex] || '请选择经营类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-mcc" :class="{'form-item-error': errorFields.mcc}" @click="openMccPicker">
            <view class="form-label">所属行业(MCC)
              <text class="required">*</text>
            </view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(mccText, 12) }" :style="{ color: mccText ? '#333' : '#999' }">{{ mccText || '请选择所属行业' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="field-hint" v-if="formData.mcc">{{ formData.mcc }}</view>
          <!-- 微信支付宝类目 -->
          <view class="form-item" id="field-wxAipayMcc" @click="openWxAipayMccPicker">
            <view class="form-label">微信支付宝类目<text class="required">*</text></view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(wxAipayMccText, 12) }" :style="{ color: wxAipayMccText ? '#333' : '#999' }">{{ wxAipayMccText || '请选择微信支付宝类目' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="field-hint" v-if="formData.wxAipayMcc">{{ formData.wxAipayMcc }}</view>
          <!-- 银联银行卡类目 -->
          <view class="form-item" id="field-ylMcc" @click="openYlMccPicker">
            <view class="form-label">银联银行卡类目<text class="required">*</text></view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(ylMccText, 12) }" :style="{ color: ylMccText ? '#333' : '#999' }">{{ ylMccText || '请选择银联银行卡类目' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="field-hint" v-if="formData.ylMcc">{{ formData.ylMcc }}</view>
          <view class="form-item" id="field-licenseCode" :class="{'form-item-error': errorFields.licenseCode}">
            <view class="form-label">证照编号
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写统一社会信用代码"
                v-model="formData.licenseCode"
            />
          </view>
          <view class="form-item" id="field-licenseType" :class="{'form-item-error': errorFields.licenseType}">
            <view class="form-label">证照类型</view>
            <picker mode="selector" :value="licenseTypeIndex" :range="licenseTypeOptions"
                    @change="onLicenseTypeChange">
              <view class="picker">
                <text :style="{ color: licenseTypeIndex >= 0 ? '#333' : '#999' }">{{ licenseTypeOptions[licenseTypeIndex] || '请选择证照类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-licenseValidityType" :class="{'form-item-error': errorFields.licenseValidityType}">
            <view class="form-label">证照有效期类型
              <text class="required">*</text>
            </view>
            <picker mode="selector" :value="licenseValidityIndex" :range="licenseValidityOptions"
                    @change="onLicenseValidityChange">
              <view class="picker">
                <text :style="{ color: licenseValidityIndex >= 0 ? '#333' : '#999' }">{{ licenseValidityOptions[licenseValidityIndex] || '请选择有效期类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-licenseBeginDate" :class="{'form-item-error': errorFields.licenseBeginDate}">
            <view class="form-label">证照有效期开始日期
              <text class="required">*</text>
            </view>
            <picker mode="date" :value="formData.licenseBeginDate" @change="onLicenseBeginDateChange">
              <view class="picker">
                <text :style="{ color: formData.licenseBeginDate ? '#333' : '#999' }">{{ formData.licenseBeginDate || '请选择开始日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-licenseEndDate" :class="{'form-item-error': errorFields.licenseEndDate}" v-if="formData.licenseValidityType === '0'">
            <view class="form-label">证照有效期截止日期
              <text class="required">*</text>
            </view>
            <picker mode="date" :value="formData.licenseEndDate" @change="onLicenseEndDateChange">
              <view class="picker">
                <text :style="{ color: formData.licenseEndDate ? '#333' : '#999' }">{{ formData.licenseEndDate || '请选择截止日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-foundDate" :class="{'form-item-error': errorFields.foundDate}">
            <view class="form-label">成立时间
              <text class="required">*</text>
            </view>
            <picker mode="date" :value="formData.foundDate" @change="onFoundDateChange">
              <view class="picker">
                <text :style="{ color: formData.foundDate ? '#333' : '#999' }">{{ formData.foundDate || '请选择成立时间' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <!-- 注册资本：始终显示，国营企业、私营企业、外资企业、事业单位、其他、集体经济必填，政府机构、个体工商户可为空 -->
          <view class="form-item" id="field-regCapital" :class="{'form-item-error': errorFields.regCapital}">
            <view class="form-label">注册资本
              <text class="required" v-if="needRegCapital">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写注册资本"
                v-model="formData.regCapital"
                type="digit"
            />
          </view>
          <view class="form-item form-item-textarea" id="field-businessScope" :class="{'form-item-error': errorFields.businessScope}">
            <view class="form-label">经营范围</view>
            <textarea
                class="form-textarea"
                placeholder="请填写经营范围"
                placeholder-style="text-align: right;"
                v-model="formData.businessScope"
                :maxlength="1000"
                auto-height
            />
          </view>
          <view class="form-item" id="field-regDetail" :class="{'form-item-error': errorFields.regDetail}" @click="showEditDialog('regDetail', '注册地址', formData.regDetail)">
            <view class="form-label">注册地址
              <text class="required">*</text>
            </view>
            <view class="form-input-marquee">
              <view class="marquee-wrapper" v-if="formData.regDetail">
                <text class="marquee-text" :class="{'marquee-animate': isTextLong(formData.regDetail, 15)}">{{ formData.regDetail }}</text>
              </view>
              <text v-else class="placeholder-text">请填写注册地址</text>
            </view>
          </view>
          <view class="form-item" id="field-regDistrictId" :class="{'form-item-error': errorFields.regDistrictId}" @click="openRegRegionPicker">
            <view class="form-label">注册区域
              <text class="required">*</text>
            </view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(regRegionText, 12) }" :style="{ color: regRegionText ? '#333' : '#999' }">{{ regRegionText || '请选择注册区域' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="form-item" id="field-districtId" :class="{'form-item-error': errorFields.districtId}" @click="openRegionPicker">
            <view class="form-label">经营区域
              <text class="required">*</text>
            </view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(regionText, 12) }" :style="{ color: regionText ? '#333' : '#999' }">{{ regionText || '请选择经营区域' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="form-item" id="field-detailAddr" :class="{'form-item-error': errorFields.detailAddr}" @click="showEditDialog('detailAddr', '经营地址', formData.detailAddr)">
            <view class="form-label">经营地址
              <text class="required">*</text>
            </view>
            <view class="form-input-marquee">
              <view class="marquee-wrapper" v-if="formData.detailAddr">
                <text class="marquee-text" :class="{'marquee-animate': isTextLong(formData.detailAddr, 15)}">{{ formData.detailAddr }}</text>
              </view>
              <text v-else class="placeholder-text">请填写经营地址</text>
            </view>
          </view>
          </template>
        </view>

        <!-- 法人信息 -->
        <view class="section-title" v-if="showLegalSection">法人信息</view>
        <view class="section" v-if="showLegalSection">
          <view class="form-item" id="field-legalCertFrontPic" :class="{'form-item-error': errorFields.legalCertFrontPic || errorFields.legalCertBackPic}">
            <view class="form-label">法人身份证照片
              <text class="required">*</text>
            </view>
            <view class="photo-upload">
              <view class="upload-item">
                <view class="upload-box" @click="uploadLegalCertFront">
                  <image
                      v-if="legalCertFrontPic"
                      :src="legalCertFrontPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="legalCertFrontPic"
                      class="delete-icon"
                      @click.stop="deleteImage('legalCertFront')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">身份证人像面</text>                  </view>
                </view>
              </view>
              <view class="upload-item">
                <view class="upload-box" @click="uploadLegalCertBack">
                  <image
                      v-if="legalCertBackPic"
                      :src="legalCertBackPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="legalCertBackPic"
                      class="delete-icon"
                      @click.stop="deleteImage('legalCertBack')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">身份证国徽面</text>                  </view>
                </view>
              </view>
            </view>
          </view>
          <!-- 法人其他字段（上传身份证解析后显示） -->
          <template v-if="showLegalFields">
          <view class="form-item" id="field-legalName" :class="{'form-item-error': errorFields.legalName}">
            <view class="form-label">法人姓名
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写法人姓名"
                v-model="formData.legalName"
                @input="markTouchedAndForceSync('touchedLegalName')"
            />
          </view>
          <view class="form-item" id="field-legalCertType" :class="{'form-item-error': errorFields.legalCertType}">
            <view class="form-label">法人证件类型
              <text class="required">*</text>
            </view>
            <picker mode="selector" :value="legalCertTypeIndex" :range="legalCertTypeOptions"
                    @change="onLegalCertTypeChange">
              <view class="picker">
                <text :style="{ color: legalCertTypeIndex >= 0 ? '#333' : '#999' }">{{ legalCertTypeOptions[legalCertTypeIndex] || '请选择证件类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-legalCertNo" :class="{'form-item-error': errorFields.legalCertNo}">
            <view class="form-label">法人证件号码
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写法人证件号码"
                v-model="formData.legalCertNo"
                @input="markTouchedAndForceSync('touchedLegalCertNo')"
            />
          </view>
          <view class="form-item" id="field-legalCertValidityType" :class="{'form-item-error': errorFields.legalCertValidityType}">
            <view class="form-label">法人证件有效期类型
              <text class="required">*</text>
            </view>
            <picker mode="selector" :value="legalCertValidityIndex" :range="legalCertValidityOptions"
                    @change="onLegalCertValidityChange">
              <view class="picker">
                <text :style="{ color: legalCertValidityIndex >= 0 ? '#333' : '#999' }">{{ legalCertValidityOptions[legalCertValidityIndex] || '请选择有效期类型' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-legalCertBeginDate" :class="{'form-item-error': errorFields.legalCertBeginDate}">
            <view class="form-label">法人证件有效期开始日期
              <text class="required">*</text>
            </view>
            <picker mode="date" :value="formData.legalCertBeginDate" @change="onLegalCertBeginDateChange">
              <view class="picker">
                <text :style="{ color: formData.legalCertBeginDate ? '#333' : '#999' }">{{ formData.legalCertBeginDate || '请选择开始日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-legalCertEndDate" :class="{'form-item-error': errorFields.legalCertEndDate}" v-if="formData.legalCertValidityType === '0'">
            <view class="form-label">法人证件有效期截止日期
              <text class="required">*</text>
            </view>
            <picker mode="date" :value="formData.legalCertEndDate" @change="onLegalCertEndDateChange">
              <view class="picker">
                <text :style="{ color: formData.legalCertEndDate ? '#333' : '#999' }">{{ formData.legalCertEndDate || '请选择截止日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" id="field-legalAddr" :class="{'form-item-error': errorFields.legalAddr}">
            <view class="form-label">法人证件地址
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写法人证件地址"
                v-model="formData.legalAddr"
            />
          </view>
          <!-- 【已隐藏】法人手机号 - 自动=联系人手机号 -->
          <view v-if="false" class="form-item">
            <view class="form-label">法人手机号</view>
            <input
                class="form-input"
                placeholder="请填写法人手机号"
                v-model="formData.legalMobileNo"
                @input="markTouched('touchedLegalMobileNo')"
                type="number"
                maxlength="11"
            />
          </view>
          </template>
        </view>

        <!-- 【已隐藏】受益人信息 - 整个区块隐藏，默认法人 -->
        <view v-if="false" class="section-title">
          <text>受益人信息</text>
          <text class="add-btn" @click="addBeneficiary">+ 添加受益人</text>
        </view>
        <view v-if="false" class="beneficiary-list">
          <view class="beneficiary-card" v-for="(item, index) in beneficiaryList" :key="index">
            <view class="beneficiary-card-header">
              <view class="beneficiary-avatar">
                <uni-icons type="person" size="20" color="#3576F5"></uni-icons>
              </view>
              <text class="beneficiary-name">{{ item.bo_name }}</text>
              <view class="beneficiary-actions">
                <view class="action-btn edit" @click="editBeneficiary(index)">
                  <uni-icons type="compose" size="14" color="#3576F5"></uni-icons>
                  <text>编辑</text>
                </view>
                <view class="action-btn delete" @click="deleteBeneficiary(index)">
                  <uni-icons type="trash" size="14" color="#ff4d4f"></uni-icons>
                  <text>删除</text>
                </view>
              </view>
            </view>
            <view class="beneficiary-card-body">
              <view class="info-row">
                <text class="info-label">证件号</text>
                <text class="info-value">{{ item.bo_no }}</text>
              </view>
              <view class="info-row">
                <text class="info-label">受益方式</text>
                <text class="info-value">{{ boModeOptions[boModeValues.indexOf(item.final_beneficiary_mode)] || item.final_beneficiary_mode }}</text>
              </view>
            </view>
          </view>
        </view>
        <view v-if="false" class="section empty-tip">
          <text class="empty-text">暂无受益人，点击上方按钮添加</text>
        </view>

      </template>

      <!-- ========== 个体商户独立表单（已注释，现在企业和个体工商户共用上方表单） ========== -->
      <!--
      <template v-if="selectedType === 'individual'">
        <view class="individual-form-wrapper">

        <view class="section-title">身份证信息</view>
        <view class="section">
          <view class="form-item">
            <view class="form-label">身份证照片
              <text class="required">*</text>
            </view>
            <view class="photo-upload">
              <view class="upload-item">
                <view class="upload-box" @click="uploadIdCardFront">
                  <image
                      v-if="idCardFrontPic"
                      :src="idCardFrontPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="idCardFrontPic"
                      class="delete-icon"
                      @click.stop="deleteImage('idCardFront')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">身份证正面</text>                  </view>
                </view>
              </view>
              <view class="upload-item">
                <view class="upload-box" @click="uploadIdCardBack">
                  <image
                      v-if="idCardBackPic"
                      :src="idCardBackPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="idCardBackPic"
                      class="delete-icon"
                      @click.stop="deleteImage('idCardBack')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">身份证反面</text>                  </view>
                </view>
              </view>
            </view>
          </view>
          <view class="form-item">
            <view class="form-label">姓名
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写姓名"
                v-model="formData.regName"
                @input="markTouchedAndForceSync('touchedRegName')"
            />
          </view>
          <view class="form-item">
            <view class="form-label">身份证号码
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写身份证号码"
                v-model="formData.legalCertNo"
                @input="markTouchedAndForceSync('touchedLegalCertNo')"
            />
          </view>
          <view class="form-item">
            <view class="form-label">证照有效期</view>
            <picker mode="selector" :value="licenseValidityIndex" :range="licenseValidityOptions"
                    @change="onLicenseValidityChange">
              <view class="picker">
                <text :style="{ color: licenseValidityIndex >= 0 ? '#333' : '#999' }">{{ licenseValidityOptions[licenseValidityIndex] || '请选择证照有效期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" v-if="formData.licenseValidityType === '0'">
            <view class="form-label">开始日期</view>
            <picker mode="date" :value="formData.legalCertBeginDate" @change="onLegalCertBeginDateChange">
              <view class="picker">
                <text :style="{ color: formData.legalCertBeginDate ? '#333' : '#999' }">{{ formData.legalCertBeginDate || '请选择开始日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item" v-if="formData.licenseValidityType === '0'">
            <view class="form-label">结束日期</view>
            <picker mode="date" :value="formData.legalCertEndDate" @change="onLegalCertEndDateChange">
              <view class="picker">
                <text :style="{ color: formData.legalCertEndDate ? '#333' : '#999' }">{{ formData.legalCertEndDate || '请选择结束日期' }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item">
            <view class="form-label">身份证地址
              <text class="required">*</text>
            </view>
            <input
                class="form-input"
                placeholder="请填写身份证地址"
                v-model="formData.legalAddr"
            />
          </view>
        </view>

        <view class="section-title">营业执照信息</view>
        <view class="section">
          <view class="form-item" @click="openRegionPicker">
            <view class="form-label">经营区域
              <text class="required">*</text>
            </view>
            <view class="picker picker-scroll">
              <view class="scroll-text-wrapper">
                <text class="scroll-text" :class="{ 'text-scroll': isTextLong(regionText, 12) }" :style="{ color: regionText ? '#333' : '#999' }">{{ regionText || '请选择经营区域' }}</text>
              </view>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </view>
          <view class="form-item" @click="showEditDialog('detailAddr', '经营详细地址', formData.detailAddr)">
            <view class="form-label">经营详细地址
              <text class="required">*</text>
            </view>
            <view class="form-input-marquee">
              <view class="marquee-wrapper" v-if="formData.detailAddr">
                <text class="marquee-text" :class="{'marquee-animate': isTextLong(formData.detailAddr, 15)}">{{ formData.detailAddr }}</text>
              </view>
              <text v-else class="placeholder-text">请填写经营详细地址</text>
            </view>
          </view>
        </view>
        </view>

        <view class="section-title">
          <text>受益人信息</text>
          <text class="add-btn" @click="addBeneficiary">+ 添加受益人</text>
        </view>
        <view class="section" v-if="beneficiaryList.length > 0">
          <view class="beneficiary-item" v-for="(item, index) in beneficiaryList" :key="index">
            <view class="beneficiary-header">
              <text class="beneficiary-name">{{ item.bo_name }}</text>
              <view class="beneficiary-actions">
                <text class="action-btn edit" @click="editBeneficiary(index)">编辑</text>
                <text class="action-btn delete" @click="deleteBeneficiary(index)">删除</text>
              </view>
            </view>
            <view class="beneficiary-info">
              <text>证件号：{{ item.bo_no }}</text>
            </view>
            <view class="beneficiary-info">
              <text>受益方式：{{ boModeOptions[boModeValues.indexOf(item.final_beneficiary_mode)] || item.final_beneficiary_mode }}</text>
            </view>
          </view>
        </view>
        <view class="section empty-tip" v-else>
          <text class="empty-text">暂无受益人，点击上方按钮添加</text>
        </view>

      </template>
      -->

      <!-- 受益人编辑弹窗 -->
      <uni-popup ref="beneficiaryPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
        <view class="picker-popup beneficiary-popup" style="border-radius: 20rpx 20rpx 0 0; width: 100%; box-sizing: border-box;">
          <view class="picker-header">
            <text class="picker-cancel" @click="cancelBeneficiary">取消</text>
            <text class="picker-title">{{ currentBeneficiaryIndex >= 0 ? '编辑受益人' : '添加受益人' }}</text>
            <text class="picker-confirm" @click="confirmBeneficiary">确定</text>
          </view>
          <scroll-view scroll-y class="beneficiary-form-scroll" style="padding: 0 32rpx 30rpx 32rpx; box-sizing: border-box;">
            <view class="beneficiary-form" style="width: 100%;">
              <view class="form-item">
                <view class="form-label">受益人名称<text class="required">*</text></view>
                <input class="form-input" placeholder="请输入受益人名称" v-model="beneficiaryForm.bo_name" />
              </view>
              <view class="form-item">
                <view class="form-label">证件类型<text class="required">*</text></view>
                <picker mode="selector" :value="boTypeIndex" :range="boTypeOptions" @change="onBoTypeChange">
                  <view class="picker">
                    <text>{{ boTypeOptions[boTypeIndex] }}</text>
                    <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
                  </view>
                </picker>
              </view>
              <view class="form-item">
                <view class="form-label">证件号码<text class="required">*</text></view>
                <input class="form-input" placeholder="请输入证件号码" v-model="beneficiaryForm.bo_no" />
              </view>
              <view class="form-item">
                <view class="form-label">证件有效期类型<text class="required">*</text></view>
                <picker mode="selector" :value="boValidityTypeIndex" :range="boValidityTypeOptions" @change="onBoValidityTypeChange">
                  <view class="picker">
                    <text>{{ boValidityTypeOptions[boValidityTypeIndex] }}</text>
                    <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
                  </view>
                </picker>
              </view>
              <view class="form-item">
                <view class="form-label">证件有效期开始<text class="required">*</text></view>
                <picker mode="date" :value="beneficiaryForm.bo_date_start" @change="onBoDateStartChange">
                  <view class="picker">
                    <text :style="{ color: beneficiaryForm.bo_date_start ? '#333' : '#999' }">{{ beneficiaryForm.bo_date_start || '请选择开始日期' }}</text>
                    <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
                  </view>
                </picker>
              </view>
              <view class="form-item" v-if="beneficiaryForm.bo_validity_type === '0'">
                <view class="form-label">证件有效期结束<text class="required">*</text></view>
                <picker mode="date" :value="beneficiaryForm.bo_deadline" @change="onBoDeadlineChange">
                  <view class="picker">
                    <text :style="{ color: beneficiaryForm.bo_deadline ? '#333' : '#999' }">{{ beneficiaryForm.bo_deadline || '请选择结束日期' }}</text>
                    <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
                  </view>
                </picker>
              </view>
              <view class="form-item">
                <view class="form-label">受益人地址<text class="required">*</text></view>
                <input class="form-input" placeholder="请输入受益人地址" v-model="beneficiaryForm.bo_address" />
              </view>
              <view class="form-item">
                <view class="form-label">受益人手机号</view>
                <input class="form-input" placeholder="请输入手机号" v-model="beneficiaryForm.bo_mobile_no" type="number" />
              </view>
              <view class="form-item">
                <view class="form-label">受益方式<text class="required">*</text></view>
                <picker mode="selector" :value="boModeIndex" :range="boModeOptions" @change="onBoModeChange">
                  <view class="picker">
                    <text>{{ boModeOptions[boModeIndex] }}</text>
                    <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
                  </view>
                </picker>
              </view>
            </view>
          </scroll-view>
        </view>
      </uni-popup>

      <!-- 银行卡信息 -->
      <view class="section-title" v-if="showSettleSection">银行卡信息</view>
      <view class="section" v-if="showSettleSection">
        <view class="form-item" id="field-bankCardPic" :class="{'form-item-error': errorFields.bankCardPic}">
          <view class="form-label">{{ formData.cardInfo.cardType === '0' ? '开户许可证' : '银行卡照片' }}
            <text class="required">*</text>
          </view>
          <view class="photo-upload single-upload">
            <view class="upload-item">
              <view class="upload-box" @click="uploadBankCard">
                <image
                    v-if="bankCardPic"
                    :src="bankCardPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="bankCardPic"
                    class="delete-icon"
                    @click.stop="deleteImage('bankCard')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">{{ formData.cardInfo.cardType === '0' ? '开户许可证' : '银行卡照片' }}</text>                </view>
              </view>
            </view>
          </view>
        </view>
        <!-- 结算账户其他字段（上传银行卡解析后显示） -->
        <template v-if="showSettleFields">
        <view class="form-item" id="field-cardType" :class="{'form-item-error': errorFields.cardType}">
          <view class="form-label">银行账户类型
            <text class="required">*</text>
          </view>
          <picker mode="selector" :value="cardTypeIndex" :range="cardTypeOptions" @change="onCardTypeChange">
            <view class="picker">
              <text :style="{ color: cardTypeIndex >= 0 ? '#333' : '#999' }">{{ cardTypeOptions[cardTypeIndex] || '请选择账户类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" id="field-cardName" :class="{'form-item-error': errorFields.cardName}">
          <view class="form-label">银行账户名
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写银行账户名"
              v-model="formData.cardInfo.cardName"
              @input="markTouched('touchedCardName')"
          />
        </view>
        <view class="form-item" id="field-cardNo" :class="{'form-item-error': errorFields.cardNo}">
          <view class="form-label">银行账号
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写银行账号"
              v-model="formData.cardInfo.cardNo"
              type="number"
          />
        </view>
        <view class="form-item" id="field-bankRegion" :class="{'form-item-error': errorFields.bankRegion}" @click="openBankRegionPicker">
          <view class="form-label">银行所在区域
            <text class="required">*</text>
          </view>
          <view class="picker picker-scroll">
            <view class="scroll-text-wrapper">
              <text class="scroll-text" :class="{ 'text-scroll': isTextLong(bankRegionText, 12) }" :style="{ color: bankRegionText ? '#333' : '#999' }">{{ bankRegionText || '请选择银行所在区域' }}</text>
            </view>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
<!--        <view class="form-item">-->
<!--          <view class="form-label">银行所在市-->
<!--            <text class="required">*</text>-->
<!--          </view>-->
<!--          <input-->
<!--              class="form-input"-->
<!--              placeholder="请填写银行所在市"-->
<!--              v-model="formData.cardInfo.areaId"-->
<!--          />-->
<!--        </view>-->
        <view class="form-item" id="field-branchCode" :class="{'form-item-error': errorFields.branchCode}" v-if="formData.cardInfo.cardType === '0'">
          <view class="form-label" style="flex-shrink: 0; white-space: nowrap; margin-right: 20rpx;">联行号
            <text class="required">*</text>
          </view>
          <view class="picker" @click="openBankBranchPicker" style="flex: 1; min-width: 0;">
            <view class="form-input-marquee" style="flex: 1;">
              <view class="marquee-wrapper" v-if="formData.cardInfo.branchName || formData.cardInfo.branchCode">
                <text class="marquee-text" :class="{'marquee-animate': isBranchNameLong}">{{ formData.cardInfo.branchName || formData.cardInfo.branchCode }}</text>
              </view>
              <text v-else class="placeholder-text">请选择联行号</text>
            </view>
            <uni-icons type="arrowright" size="16" color="#999" style="flex-shrink: 0;"></uni-icons>
          </view>
        </view>
        <view class="form-item" id="field-settleCertFrontPic" :class="{'form-item-error': errorFields.settleCertFrontPic || errorFields.settleCertBackPic}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">持卡人身份证照片
            <text class="required">*</text>
          </view>
          <view class="photo-upload">
            <view class="upload-item">
              <view class="upload-box" @click="uploadSettleCertFrontPic">
                <image
                    v-if="settleCertFrontPic"
                    :src="settleCertFrontPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="settleCertFrontPic"
                    class="delete-icon"
                    @click.stop="deleteImage('settleCertFrontPic')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">身份证人像面</text>                </view>
              </view>
            </view>
            <view class="upload-item">
              <view class="upload-box" @click="uploadSettleCertBackPic">
                <image
                    v-if="settleCertBackPic"
                    :src="settleCertBackPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="settleCertBackPic"
                    class="delete-icon"
                    @click.stop="deleteImage('settleCertBackPic')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">身份证国徽面</text>                </view>
              </view>
            </view>
          </view>
        </view>
        <view class="form-item" id="field-certType" :class="{'form-item-error': errorFields.certType}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">持卡人证件类型
            <text class="required">*</text>
          </view>
          <picker mode="selector" :value="certTypeIndex" :range="certTypeOptions" @change="onCertTypeChange">
            <view class="picker">
              <text :style="{ color: certTypeIndex >= 0 ? '#333' : '#999' }">{{ certTypeOptions[certTypeIndex] || '请选择证件类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" id="field-certNo" :class="{'form-item-error': errorFields.certNo}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">持卡人证件号码
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写持卡人证件号码"
              v-model="formData.cardInfo.certNo"
              @input="markTouched('touchedCardCertNo')"
          />
        </view>
        <view class="form-item" id="field-certValidityType" :class="{'form-item-error': errorFields.certValidityType}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">持卡人证件有效期类型
            <text class="required">*</text>
          </view>
          <picker mode="selector" :value="certValidityTypeIndex" :range="certValidityTypeOptions" @change="onCertValidityTypeChange">
            <view class="picker">
              <text :style="{ color: certValidityTypeIndex >= 0 ? '#333' : '#999' }">{{ certValidityTypeOptions[certValidityTypeIndex] || '请选择有效期类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" id="field-certBeginDate" :class="{'form-item-error': errorFields.certBeginDate}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">持卡人证件有效期开始日期
            <text class="required">*</text>
          </view>
          <picker mode="date" :value="formData.cardInfo.certBeginDate" @change="onCertBeginDateChange">
            <view class="picker">
              <text :style="{ color: formData.cardInfo.certBeginDate ? '#333' : '#999' }">{{ formData.cardInfo.certBeginDate || '请选择开始日期' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" id="field-certEndDate" :class="{'form-item-error': errorFields.certEndDate}" v-if="formData.cardInfo.cardType !== '0' && formData.cardInfo.certValidityType === '0'">
          <view class="form-label">持卡人证件有效期截止日期
            <text class="required">*</text>
          </view>
          <picker mode="date" :value="formData.cardInfo.certEndDate" @change="onCertEndDateChange">
            <view class="picker">
              <text :style="{ color: formData.cardInfo.certEndDate ? '#333' : '#999' }">{{ formData.cardInfo.certEndDate || '请选择截止日期' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" id="field-mp" :class="{'form-item-error': errorFields.mp}" v-if="formData.cardInfo.cardType !== '0'">
          <view class="form-label">结算人手机号</view>
          <input
              class="form-input"
              placeholder="请填写结算人手机号"
              v-model="formData.cardInfo.mp"
              type="number"
              maxlength="11"
          />
        </view>

        <!-- 开户许可证字段已移除UI，数据通过bankCardPic自动同步到regAcctPic -->

        <!-- 基本存款账户编号（对公账户，部分地区必填） -->
        <view class="form-item" id="field-openLicenceNo" :class="{'form-item-error': errorFields.openLicenceNo}" v-if="formData.cardInfo.cardType === '0'">
          <view class="form-label">
            基本存款账户编号
            <text class="required" v-if="isOpenLicenceNoRequired">*</text>
            <uni-icons type="info" size="16" color="#999" @click="showOpenLicenceNoTip" style="margin-left: 8rpx;"></uni-icons>
          </view>
          <input
              class="form-input"
              placeholder="部分地区必填"
              v-model="formData.openLicenceNo"
          />
        </view>

        <!-- 授权委托书（对私非法人结算必填） -->
        <view class="form-item" id="field-authEntrustPic" :class="{'form-item-error': errorFields.authEntrustPic}" v-if="formData.cardInfo.cardType === '2'">
          <view class="form-label">授权委托书
            <text class="required">*</text>
            <text class="template-link" @click="downloadAuthEntrustTemplate">下载模板</text>
          </view>
          <view class="photo-upload single-upload">
            <view class="upload-item">
              <view class="upload-box" @click="uploadAuthEntrustPic">
                <image
                    v-if="authEntrustPic && !authEntrustPicIsDoc"
                    :src="authEntrustPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view v-else-if="authEntrustPic && authEntrustPicIsDoc" class="doc-placeholder">
                  <uni-icons type="paperclip" size="36" color="#017afe"></uni-icons>
                  <text class="doc-text">{{ authEntrustPicFileName || '文档已上传' }}</text>
                </view>
                <view
                    v-if="authEntrustPic"
                    class="delete-icon"
                    @click.stop="deleteImage('authEntrustPic')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-if="!authEntrustPic" class="upload-placeholder">
                  <uni-icons type="plusempty" size="36"></uni-icons>
                  <text class="upload-text">上传图片/文档</text>
                </view>
              </view>
            </view>
          </view>
        </view>
        <!-- 取现类型 -->
        <view class="form-item">
          <view class="form-label">
            <text>取现类型</text>
            <text class="required">*</text>
          </view>
          <picker mode="selector" :range="cashTypeOptions" :range-key="'text'" @change="onCashTypeChange">
            <view class="picker">
              <text :style="{ color: cashTypeText ? '#333' : '#999' }">{{ cashTypeText || '请选择取现类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        </template>
      </view>

      <!-- 经营信息（原联系信息） -->
      <view class="section-title" v-if="showBusinessSection">经营信息</view>
      <view class="section" v-if="showBusinessSection">
        <!-- 【已移入】商户简称 - 从营业执照移入 -->
        <view class="form-item" id="field-shortName" :class="{'form-item-error': errorFields.shortName}">
          <view class="form-label">商户简称
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写商户简称"
              v-model="formData.shortName"
              @input="markTouchedAndSync('touchedShortName')"
          />
        </view>
        <!-- 【已隐藏】商户英文名称 -->
        <view class="form-item" v-if="false">
          <view class="form-label">商户英文名称</view>
          <input
              class="form-input"
              placeholder="请填写商户英文名称"
              v-model="formData.merEnName"
          />
        </view>
        <!-- 【已隐藏】联系人姓名 - 自动=法人姓名 -->
        <view v-if="false" class="form-item">
          <view class="form-label">联系人姓名</view>
          <input
              class="form-input"
              placeholder="默认法人姓名"
              v-model="formData.contactName"
              @input="markTouched('touchedContactName')"
          />
        </view>
        <view class="form-item" id="field-contactMobileNo" :class="{'form-item-error': errorFields.contactMobileNo}">
          <view class="form-label">联系人手机号
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写法人实名手机号"
              v-model="formData.contactMobileNo"
              @input="markTouchedAndForceSync('touchedContactMobileNo')"
              type="number"
          />
        </view>
        <view class="form-item" id="field-contactEmail" :class="{'form-item-error': errorFields.contactEmail}">
          <view class="form-label">联系人电子邮箱
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写电子邮箱"
              v-model="formData.contactEmail"
          />
        </view>
        <!-- 【已隐藏】管理员账号 - 不必填 -->
        <view v-if="false" class="form-item" id="field-loginName" :class="{'form-item-error': errorFields.loginName}">
          <view class="form-label">管理员账号
            <text class="required">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写管理员账号"
              v-model="formData.loginName"
          />
        </view>
        <!-- 【已隐藏】客服电话 - 自动=联系人手机号 -->
        <view v-if="false" class="form-item">
          <view class="form-label">客服电话</view>
          <input
              class="form-input"
              placeholder="请填写客服电话"
              v-model="formData.servicePhone"
              @input="markTouched('touchedServicePhone')"
          />
        </view>
        <!-- 【已隐藏】商户通知方式 - 默认A（短信+邮箱） -->
        <view v-if="false" class="form-item">
          <view class="form-label">商户通知方式</view>
          <picker mode="selector" :value="smsSendFlagIndex < 0 ? 0 : smsSendFlagIndex" :range="smsSendFlagOptions"
                  @change="onSmsSendFlagChange">
            <view class="picker">
              <text>{{ smsSendFlagIndex >= 0 ? smsSendFlagOptions[smsSendFlagIndex] : '请选择通知方式' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
      </view>

      <!-- 店铺照片 -->
      <view class="section-title" v-if="showStoreSection">店铺照片<text class="required">*</text></view>
      <view class="section" v-if="showStoreSection">
        <view class="photo-upload-grid">
          <view
              class="grid-item"
              v-for="(item, index) in storePhotos"
              :key="index"
          >
            <view class="photo-title">{{ item.title }}<text class="required">*</text></view>
            <view class="upload-box" @click="uploadStorePhoto(index)">
              <image
                  v-if="item.url"
                  :src="item.url"
                  class="store-image"
                  mode="aspectFill"
              ></image>
              <view v-else class="upload-placeholder">
                <uni-icons
                    type="plusempty"
                    size="28"
                    color="#ccc"
                ></uni-icons>
              </view>
              <view
                  v-if="item.url"
                  class="delete-icon"
                  @click.stop="deleteStorePhoto(index)"
              >
                <uni-icons
                    type="closeempty"
                    size="20"
                    color="#fff"
                ></uni-icons>
              </view>
            </view>
          </view>
        </view>
      </view>
    </scroll-view>

    <!-- 底部按钮 -->
    <view
        v-if="!isPopupOpen"
        class="footer"
        :class="{ 'footer-safe': isIPhoneX }"
    >
      <view class="btn-group">
        <button
            class="submit-btn"
            type="primary"
            @click="submitForm"
            :loading="isSubmitting"
        >
          提交申请
        </button>
      </view>
    </view>

    <!-- 错误提示弹窗 -->
    <uni-popup ref="errorPopup" type="center" :mask-click="false">
      <view class="error-modal">
        <view class="error-modal-title">{{ errorModalTitle }}</view>
        <view class="error-modal-content">
          <view class="error-item" v-for="(item, index) in errorModalList" :key="index">
            <text class="error-index">{{ index + 1 }}.</text>
            <text class="error-text">{{ item }}</text>
          </view>
        </view>
        <view class="error-modal-footer">
          <button class="error-modal-btn" @click="closeErrorModal">我知道了</button>
        </view>
      </view>
    </uni-popup>

    <!-- MCC选择器弹框 -->
    <uni-popup ref="mccPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="closeMccPicker">取消</text>
          <text class="picker-title">选择所属行业</text>
          <text class="picker-confirm" @click="confirmMcc">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="mccSearchKeyword" placeholder="搜索行业名称或MCC编码" @change="searchMcc" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <view class="mcc-list">
            <view
              v-for="(item, index) in filteredMccList"
              :key="index"
              class="mcc-item"
              :class="{ 'active': isMccActive(item) }"
              @click="selectMcc(item)"
            >
              <view class="mcc-item-header">
                <view class="mcc-name">{{ item['HFMCC名称'] }}</view>
                <view class="mcc-code">{{ item['HFMCC code'] }}</view>
              </view>
              <view class="mcc-item-detail">
                <view class="mcc-category">{{ item['HFMCC大类名称'] }} / {{ item['HFMCC小类名称'] }}</view>
              </view>
            </view>
            <view v-if="filteredMccList.length === 0" class="empty-tip">
              <text>未找到匹配的行业</text>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 微信支付宝类目选择器弹框 -->
    <uni-popup ref="wxAipayMccPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="closeWxAipayMccPicker">取消</text>
          <text class="picker-title">选择微信支付宝类目</text>
          <text class="picker-confirm" @click="confirmWxAipayMcc">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="wxAipayMccSearchKeyword" placeholder="搜索MCC编码或经营类目" @change="searchWxAipayMcc" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <view class="mcc-list">
            <view
              v-for="(item, index) in filteredWxAipayMccList"
              :key="index"
              class="mcc-item"
              :class="{ 'active': isWxAipayMccActive(item) }"
              @click="selectWxAipayMcc(item)"
            >
              <view class="mcc-item-header">
                <view class="mcc-name">{{ item['经营类目三级'] || item['经营类目二级'] || item['经营类目一级'] }}</view>
                <view class="mcc-code">{{ item['MCC码'] }}</view>
              </view>
              <view class="mcc-item-detail">
                <view class="mcc-category">{{ item['经营类目一级'] }} / {{ item['经营类目二级'] }}</view>
              </view>
              <view class="mcc-item-special" v-if="item['特殊资质']">
                <text class="special-text">{{ item['特殊资质'] }}</text>
              </view>
            </view>
            <view v-if="filteredWxAipayMccList.length === 0" class="empty-tip">
              <text>未找到匹配的MCC</text>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 银联银行卡类目选择器弹框 -->
    <uni-popup ref="ylMccPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="closeYlMccPicker">取消</text>
          <text class="picker-title">选择银联银行卡类目</text>
          <text class="picker-confirm" @click="confirmYlMcc">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="ylMccSearchKeyword" placeholder="搜索MCC编码或经营类目" @change="searchYlMcc" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <view class="mcc-list">
            <view
              v-for="(item, index) in filteredYlMccList"
              :key="index"
              class="mcc-item"
              :class="{ 'active': isYlMccActive(item) }"
              @click="selectYlMcc(item)"
            >
              <view class="mcc-item-header">
                <view class="mcc-name">{{ item['经营类目三级'] || item['经营类目二级'] || item['经营类目一级'] }}</view>
                <view class="mcc-code">{{ item['MCC码'] }}</view>
              </view>
              <view class="mcc-item-detail">
                <view class="mcc-category">{{ item['经营类目一级'] }} / {{ item['经营类目二级'] }}</view>
              </view>
            </view>
            <view v-if="filteredYlMccList.length === 0" class="empty-tip">
              <text>未找到匹配的MCC</text>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 注册区域选择弹窗（三级级联） -->
    <uni-popup ref="regRegionPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="cancelRegRegion">取消</text>
          <text class="picker-title">选择注册区域</text>
          <text class="picker-confirm" @click="confirmRegRegion">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="regRegionSearchKeyword" placeholder="搜索省市区" @change="searchRegRegion" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <!-- 搜索结果模式 -->
          <view v-if="regRegionSearchKeyword" class="region-search-list">
            <view
              v-for="(item, index) in filteredRegRegionList"
              :key="index"
              class="region-search-item"
              @click="selectRegRegionFromSearch(item)"
            >
              <text>{{ item.fullPath }}</text>
              <uni-icons v-if="tempRegRegion.province === item.province && tempRegRegion.city === item.city && tempRegRegion.district === item.district" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
            </view>
            <view v-if="filteredRegRegionList.length === 0" class="empty-tip">
              <text>未找到匹配的地区</text>
            </view>
          </view>
          <!-- 级联选择模式 -->
          <view v-else class="region-cascade">
            <view class="region-tabs">
              <view
                class="region-tab"
                :class="{ 'active': regRegionLevel === 0 }"
                @click="regRegionLevel = 0"
              >
                <text :style="{ color: tempRegRegion.province ? '#333' : '#999' }">{{ tempRegRegion.province || '请选择省份' }}</text>
              </view>
              <view
                v-if="tempRegRegion.province"
                class="region-tab"
                :class="{ 'active': regRegionLevel === 1 }"
                @click="regRegionLevel = 1"
              >
                <text :style="{ color: tempRegRegion.city ? '#333' : '#999' }">{{ tempRegRegion.city || '请选择城市' }}</text>
              </view>
              <view
                v-if="tempRegRegion.city"
                class="region-tab"
                :class="{ 'active': regRegionLevel === 2 }"
                @click="regRegionLevel = 2"
              >
                <text :style="{ color: tempRegRegion.district ? '#333' : '#999' }">{{ tempRegRegion.district || '请选择区县' }}</text>
              </view>
            </view>
            <view class="region-list">
              <view v-if="regRegionLevel === 0" class="region-items">
                <view
                  v-for="(data, key) in regionData"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegRegion.province === key }"
                  @click="selectRegProvince(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegRegion.province === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <view v-if="regRegionLevel === 1 && currentRegProvinceData" class="region-items">
                <view
                  v-for="(data, key) in currentRegProvinceData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegRegion.city === key }"
                  @click="selectRegCity(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegRegion.city === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <view v-if="regRegionLevel === 2 && currentRegCityData" class="region-items">
                <view
                  v-for="(code, key) in currentRegCityData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegRegion.district === key }"
                  @click="selectRegDistrict(key, code)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegRegion.district === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 经营区域选择弹窗 -->
    <uni-popup ref="regionPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="cancelRegion">取消</text>
          <text class="picker-title">选择经营区域</text>
          <text class="picker-confirm" @click="confirmRegion">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="regionSearchKeyword" placeholder="搜索省市区" @change="searchRegion" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <!-- 搜索结果模式 -->
          <view v-if="regionSearchKeyword" class="region-search-list">
            <view
              v-for="(item, index) in filteredRegionList"
              :key="index"
              class="region-search-item"
              @click="selectRegionFromSearch(item)"
            >
              <text>{{ item.fullPath }}</text>
              <uni-icons v-if="tempRegion.province === item.province && tempRegion.city === item.city && tempRegion.district === item.district" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
            </view>
            <view v-if="filteredRegionList.length === 0" class="empty-tip">
              <text>未找到匹配的地区</text>
            </view>
          </view>
          <!-- 级联选择模式 -->
          <view v-else class="region-cascade">
            <view class="region-tabs">
              <view
                class="region-tab"
                :class="{ 'active': regionLevel === 0 }"
                @click="regionLevel = 0"
              >
                <text :style="{ color: tempRegion.province ? '#333' : '#999' }">{{ tempRegion.province || '请选择省份' }}</text>
              </view>
              <view
                v-if="tempRegion.province"
                class="region-tab"
                :class="{ 'active': regionLevel === 1 }"
                @click="regionLevel = 1"
              >
                <text :style="{ color: tempRegion.city ? '#333' : '#999' }">{{ tempRegion.city || '请选择城市' }}</text>
              </view>
              <view
                v-if="tempRegion.city"
                class="region-tab"
                :class="{ 'active': regionLevel === 2 }"
                @click="regionLevel = 2"
              >
                <text :style="{ color: tempRegion.district ? '#333' : '#999' }">{{ tempRegion.district || '请选择区县' }}</text>
              </view>
            </view>
            <view class="region-list">
              <view v-if="regionLevel === 0" class="region-items">
                <view
                  v-for="(data, key) in regionData"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegion.province === key }"
                  @click="selectProvince(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegion.province === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <view v-if="regionLevel === 1 && currentProvinceData" class="region-items">
                <view
                  v-for="(data, key) in currentProvinceData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegion.city === key }"
                  @click="selectCity(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegion.city === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <view v-if="regionLevel === 2 && currentCityData" class="region-items">
                <view
                  v-for="(code, key) in currentCityData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegion.district === key }"
                  @click="selectDistrict(key, code)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegion.district === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 银行所在区域选择弹窗 -->
    <uni-popup ref="bankRegionPopup" type="bottom" :safe-area-inset-bottom="true" background-color="#fff">
      <view class="picker-popup" style="border-radius: 20rpx 20rpx 0 0;">
        <view class="picker-header">
          <text class="picker-cancel" @click="cancelBankRegion">取消</text>
          <text class="picker-title">选择银行所在区域</text>
          <text class="picker-confirm" @click="confirmBankRegion">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="bankRegionSearchKeyword" placeholder="搜索省市" @change="searchBankRegion" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <!-- 搜索结果模式 -->
          <view v-if="bankRegionSearchKeyword" class="region-search-list">
            <view
              v-for="(item, index) in filteredBankRegionList"
              :key="index"
              class="region-search-item"
              @click="selectBankRegionFromSearch(item)"
            >
              <text>{{ item.fullPath }}</text>
              <uni-icons v-if="tempBankRegion.province === item.province && tempBankRegion.city === item.city" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
            </view>
            <view v-if="filteredBankRegionList.length === 0" class="empty-tip">
              <text>未找到匹配的地区</text>
            </view>
          </view>
          <!-- 级联选择模式 -->
          <view v-else class="region-cascade">
            <view class="region-tabs">
              <view
                class="region-tab"
                :class="{ 'active': bankRegionLevel === 0 }"
                @click="bankRegionLevel = 0"
              >
                <text :style="{ color: tempBankRegion.province ? '#333' : '#999' }">{{ tempBankRegion.province || '请选择省份' }}</text>
              </view>
              <view
                v-if="tempBankRegion.province"
                class="region-tab"
                :class="{ 'active': bankRegionLevel === 1 }"
                @click="bankRegionLevel = 1"
              >
                <text :style="{ color: tempBankRegion.city ? '#333' : '#999' }">{{ tempBankRegion.city || '请选择城市' }}</text>
              </view>
            </view>
            <view class="region-list">
              <view v-if="bankRegionLevel === 0" class="region-items">
                <view
                  v-for="(data, key) in regionData"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempBankRegion.province === key }"
                  @click="selectBankProvince(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempBankRegion.province === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <view v-if="bankRegionLevel === 1 && currentBankProvinceData" class="region-items">
                <view
                  v-for="(data, key) in currentBankProvinceData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempBankRegion.city === key }"
                  @click="selectBankCity(key, data)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempBankRegion.city === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 联行号选择弹窗 -->
    <BankBranchPicker ref="bankBranchPicker"></BankBranchPicker>
  </view>
</template>

<script>
import baseURL from "@/utils/BaseUrl.js";
import {validateIdCard, validatePhone} from "@/utils/validate.js";
import {safeApiCall} from "@/utils/auth.js";
import { imageUtil } from '@/utils/imageUtil';
import BankBranchPicker from './components/BankBranchPicker/BankBranchPicker.vue';

/**
 * 静态业务数据（MCC 行业码 / 地区码 JSON）托管地址 —— 集中配置，勿在页面里散写域名。
 *
 * ⚠️ 2026-09-19 探活结论（完整证据见 F:\AI\DP\_fix_report_shop_domain.md）：
 *   - https://q.100xc.top/api/files/images/public/mcc.json  → 404（Spring 404 JSON；生产
 *     /www/wwwroot/ht-backend/uploads/images/public/ 下只有 mine-banner.png，无这些 JSON）
 *   - https://3.100xc.top、https://31.100xc.top 同名路径     → 200 但 Content-Type: text/html
 *     （nginx SPA 兜底 index.html，434 字节，不是 JSON）
 *   - https://12.100xc.top、https://117.72.65.165:9999       → 无法连通
 *   - 只有遗留测试域名 qaw.wwyxc.xyz 实测 200 + application/json（mcc.json 90823 字节，
 *     与仓库内 subpages/maincertification/mcc.json 大小一致）
 * 换域名会让上线流程直接坏掉，故此处**保留**该域名，仅把散落的硬编码集中到此常量。
 * 待运维把 mcc.json / wx-zfb-mcc.json / yl-mcc.json / region.json 放到生产
 * uploads/images/public/ 后，改成 baseURL + '/files/images/public'
 * （= https://q.100xc.top/api/files/images/public）即可，同时需把该域名加入微信「request 合法域名」。
 */
const STATIC_DATA_BASE = 'https://qaw.wwyxc.xyz/api/files/images/public';

export default {
  components: {
    BankBranchPicker
  },
  data() {
    return {
      isEdit: false,        // 是否为编辑模式（补件/修改）
      huifuId: '',          // 汇付ID（编辑模式时使用）
      // 错误提示弹窗
      errorModalTitle: '',
      errorModalList: [],
      selectedType: "",
      typeOptions: [
        {text: "企业", value: "enterprise"},
        {text: "个体户", value: "individual"},
      ],

      // 表单数据
      formData: {
        // 基本信息
        regName: "",
        shortName: "",
        receiptName: "",
        merEnName: "",
        entType: "",
        busiType: "1",  // 默认实体经营（隐藏字段）
        mcc: "",
        wxAipayMcc: "",       // 微信支付宝类目
        ylMcc: "",            // 银联银行卡类目
        sceneType: "OFFLINE",  // 默认线下场景（隐藏字段）
        licenseCode: "",
        licenseType: "NATIONAL_LEGAL_MERGE",
        licenseValidityType: "1",  // 默认长期有效
        licenseBeginDate: "",
        licenseEndDate: "",
        foundDate: "",
        regCapital: "",
        businessScope: "",
        regDetail: "",
        detailAddr: "",

        // 地区信息
        provId: "",
        areaId: "",
        districtId: "",
        // 注册地区信息
        regProvId: "",
        regAreaId: "",
        regDistrictId: "",

        // 法人信息
        legalName: "",
        legalCertType: "00",
        legalCertNo: "",
        legalCertValidityType: "0",
        legalCertBeginDate: "",
        legalCertEndDate: "",
        legalAddr: "",
        legalMobileNo: "",

        // 联系信息
        contactName: "",
        contactMobileNo: "",
        contactEmail: "",
        loginName: "",
        servicePhone: "",
        smsSendFlag: "A",  // 默认短信+邮箱（隐藏字段）

        // 银行卡信息
        cardInfo: {
          cardType: "0",  // 默认对公账户
          cardName: "",
          cardNo: "",
          provId: "",
          areaId: "",
          branchCode: "",
          branchName: "",  // 联行名称（用于显示）
          bankCode: "",    // 总行银行号
          bankName: "",    // 总行银行名称
          certType: "00",
          certNo: "",
          certValidityType: "",
          certBeginDate: "",
          certEndDate: "",
          mp: ""
        },

        // 结算相关图片
        openLicenceNo: ""
      },

      // ========== 费率配置（从后端动态获取） ==========
      feeRateConfig: {
        settle: {},  // 结算费率，页面加载时从后端获取
        cash: {}     // 取现费率，页面加载时从后端获取
      },

      // ========== 结算配置 ==========
      settleConfig: {
        settle_cycle: "D1",           // 结算周期：T1=下个工作日，D1=下个自然日，TS=笔笔结算
        settle_pattern: "P0",         // 结算方式：P0=批次结算
        settle_batch_no: "100",       // 结算批次号：100=1点余额结算
        out_settle_flag: "2",         // 手续费外扣标记：2=内扣
        is_priority_receipt: "N",     // 是否优先到账：N=否
        fixed_ratio: "0.05",          // D1节假日结算手续费率(%)
        constant_amt: "0.00",         // D1节假日结算手续费固定金额
      },
      settleCycleText: "下个自然日到账(D1)",
      settleCycleOptions: [
        { text: "下个工作日到账(T1)", value: "T1" },
        { text: "下个自然日到账(D1)", value: "D1" },
        { text: "笔笔结算(TS)", value: "TS" },
      ],

      // ========== 取现配置 ==========
      cashConfig: {
        cash_type: "D1",              // 取现类型：T1=下个工作日，D1=下个自然日，D0=当日含当天，DM=当日不含当天
        fix_amt: "0.00",              // 提现手续费固定金额
        fee_rate: "0.05",             // 提现手续费率
        out_fee_flag: "2",            // 手续费外扣标记：2=内扣
        is_priority_receipt: "N",     // 是否优先到账：N=否
      },
      cashTypeText: "下个自然日到账(D1)",
      cashTypeOptions: [
        { text: "下个工作日到账(T1)", value: "T1" },
        { text: "下个自然日到账(D1)", value: "D1" },
      ],

      // ========== 受益人列表 ==========
      beneficiaryList: [],  // 受益人列表
      showBeneficiaryPopup: false,  // 受益人编辑弹窗
      currentBeneficiaryIndex: -1,  // 当前编辑的受益人索引，-1表示新增
      beneficiaryForm: {
        bo_name: "",           // 受益人名称
        bo_type: "00",         // 受益人证件类型，默认身份证
        bo_no: "",             // 受益人证件号
        bo_validity_type: "0", // 证件有效期类型，0=非长期，1=长期
        bo_date_start: "",     // 证件有效期开始时间
        bo_deadline: "",       // 证件有效期结束时间
        bo_address: "",        // 受益人地址
        bo_mobile_no: "",      // 受益人手机号
        final_beneficiary_mode: "A01",  // 最终受益人受益方式
      },
      // 受益人证件类型选择器
      boTypeIndex: 0,
      boTypeOptions: ["身份证", "护照", "军官证", "士兵证", "回乡证", "户口本", "外国护照", "其他", "暂住证", "警官证", "文职干部证", "港澳同胞回乡证", "营业执照"],
      boTypeValues: ["00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12"],
      // 最终受益人受益方式选择器
      boModeIndex: 0,
      boModeOptions: ["直接或间接控股25%（含）以上", "通过人事、财务等其他方式对公司进行控制", "高级管理人员", "法人或公司负责人", "其他"],
      boModeValues: ["A01", "A02", "A03", "A04", "A05"],
      // 受益人证件有效期类型选择器
      boValidityTypeIndex: 0,
      boValidityTypeOptions: ["非长期有效", "长期有效"],
      boValidityTypeValues: ["0", "1"],

      // 图片相关
      licensePic: "",
      legalCertFrontPic: "",
      legalCertBackPic: "",
      idCardFrontPic: "",
      idCardBackPic: "",
      bankCardPic: "",
      regAcctPic: "",
      settleCertFrontPic: "",
      settleCertBackPic: "",
      authEntrustPic: "",
      authEntrustPicIsDoc: false, // 授权委托书是否为文档类型
      authEntrustPicFileName: "", // 授权委托书文件名（文档时显示）
      lastChosenFileSize: 0, // 最近选择的文件大小，用于OCR判断
      storePhotos: [
        {title: "门头照片", url: "", field: "storeHeaderPic"},
        {title: "店内照片", url: "", field: "storeIndoorPic"},
        {title: "收银台照片", url: "", field: "storeCashierDeskPic"},
      ],

      // 选择器相关
      entTypeIndex: -1,
      entTypeOptions: ["政府机构", "国营企业", "私营企业", "外资企业", "个体工商户", "其它组织", "事业单位", "业主委员会"],
      entTypeValues: ["1", "2", "3", "4", "5", "6", "7", "9"],

      // 经营类型选择器
      busiTypeIndex: 0,  // 默认选中"实体经营"
      busiTypeOptions: ["实体经营", "虚拟经营"],
      busiTypeValues: ["1", "2"],

      // MCC弹窗选择器相关
      mccList: [],
      filteredMccList: [],
      mccSearchKeyword: '',
      tempMcc: '',
      mccText: '',

      // 微信支付宝类目选择器相关
      wxAipayMccList: [],
      filteredWxAipayMccList: [],
      wxAipayMccSearchKeyword: '',
      tempWxAipayMcc: '',
      wxAipayMccText: '',

      // 银联银行卡类目选择器相关
      ylMccList: [],
      filteredYlMccList: [],
      ylMccSearchKeyword: '',
      tempYlMcc: '',
      ylMccText: '',

      sceneTypeIndex: 1,  // 默认选中"线下场景"
      sceneTypeOptions: ["线上场景", "线下场景", "线上线下"],
      sceneTypeValues: ["ONLINE", "OFFLINE", "ALL"],

      licenseValidityIndex: 1,  // 默认长期有效
      licenseValidityOptions: ["非长期有效", "长期有效"],
      licenseValidityValues: ["0", "1"],

      legalCertTypeIndex: 0,
      legalCertTypeOptions: ["身份证", "港澳台居民来往内地通行证", "外国人居留证", "港澳台居住证", "其它证件"],
      legalCertTypeValues: ["00", "04", "13", "14", "15"],

      legalCertValidityIndex: 0,
      legalCertValidityOptions: ["非长期有效", "长期有效"],
      legalCertValidityValues: ["0", "1"],

      cardTypeIndex: 0,  // 默认对公账户
      cardTypeOptions: ["对公账户", "对私法人账户", "对私非法人账户"],
      cardTypeValues: ["0", "1", "2"],

      certTypeIndex: 0,
      certTypeOptions: ["身份证", "港澳台居民来往内地通行证", "外国人居留证", "港澳台居住证", "其它证件"],
      certTypeValues: ["00", "04", "13", "14", "15"],

      // 持卡人证件有效期类型选择器
      certValidityTypeOptions: ["非长期有效", "长期有效"],
      certValidityTypeValues: ["0", "1"],
      certValidityTypeIndex: -1,

      // 通知方式选择器
      smsSendFlagIndex: -1,
      smsSendFlagOptions: ["不通知", "短信通知", "邮件通知", "短信+邮件"],
      smsSendFlagValues: ["", "M", "E", "A"],

      // 证照类型选择器
      licenseTypeIndex: 0,
      licenseTypeOptions: ["三证合一营业执照", "普通营业执照", "事业单位法人证书", "民办非企业登记证书", "社会团体法人登记证书", "组织机构代码证"],
      licenseTypeValues: ["NATIONAL_LEGAL_MERGE", "NATIONAL_LEGAL", "PUBLIC_SERVICE_LEGAL", "PRIVATE_NONPROFIT_LEGAL", "SOCIAL_ORGANIZATION_LEGAL", "ORG_CODE_CERT"],

      // 三级联动地区选择器相关
      regionData: null,
      showRegionPicker: false,
      showRegRegionPicker: false,
      showBankRegionPicker: false,
      regionSearchKeyword: '',
      regRegionSearchKeyword: '',
      bankRegionSearchKeyword: '',
      filteredRegionList: [],
      filteredRegRegionList: [],
      filteredBankRegionList: [],
      regionLevel: 0,
      regRegionLevel: 0,
      bankRegionLevel: 0,
      tempRegion: { province: '', provinceCode: '', city: '', cityCode: '', district: '', districtCode: '' },
      tempRegRegion: { province: '', provinceCode: '', city: '', cityCode: '', district: '', districtCode: '' },
      tempBankRegion: { province: '', provinceCode: '', city: '', cityCode: '' },
      currentProvinceData: null,
      currentCityData: null,
      currentRegProvinceData: null,
      currentRegCityData: null,
      currentBankProvinceData: null,
      regionText: '',
      regRegionText: '',
      bankRegionText: '',

      // 系统信息
      statusBarHeight: 0,
      isIPhoneX: false,
      isSubmitting: false,
      isPopupOpen: false,
      // 错误字段标识
      errorFields: {},
      region: ['', '', ''],
      cardRegion: ['', '', ''],
      regRegion: ['', '', ''],
      // 编辑弹窗
      editDialogVisible: false,
      editDialogTitle: '',
      editDialogField: '',
      editDialogValue: '',

      // 待处理的编码（用于编辑模式，等数据加载后设置显示文本）
      pendingRegionCodes: null,        // { provId, areaId, districtId } 经营区域
      pendingRegRegionCodes: null,     // { provId, areaId, districtId } 注册区域
      pendingBankRegionCodes: null,    // { provId, areaId } 银行所在区域
      pendingMcc: null,
      pendingWxAipayMcc: null,
      pendingYlMcc: null,

      // 手动修改标记（用于编辑模式自动赋值保护）
      touchedRegName: false,
      touchedShortName: false,
      touchedReceiptName: false,
      touchedLegalName: false,
      touchedContactName: false,
      touchedContactMobileNo: false,
      touchedLegalMobileNo: false,
      touchedServicePhone: false,
      touchedLegalCertType: false,
      touchedLegalCertNo: false,
      touchedLegalCertValidityType: false,
      touchedLegalCertBeginDate: false,
      touchedLegalCertEndDate: false,
      touchedLegalCertFrontPic: false,
      touchedLegalCertBackPic: false,
      touchedBankCardPic: false,
      touchedCardType: false,
      touchedCardName: false,
      touchedCardCertType: false,
      touchedCardCertNo: false,
      touchedCardCertValidityType: false,
      touchedCardCertBeginDate: false,
      touchedCardCertEndDate: false,
      touchedSettleCertFrontPic: false,
      touchedSettleCertBackPic: false,
      touchedRegAcctPic: false,

      // ========== 渐进式表单状态 ==========
      showLicenseFields: false,      // 营业执照其他字段是否显示（上传图片解析后=true）
      showLegalSection: false,       // 法人信息模块是否显示（营业执照填完后=true）
      showLegalFields: false,        // 法人其他字段是否显示（上传身份证解析后=true）
      showSettleSection: false,      // 银行卡信息模块是否显示（法人信息填完后=true）
      showSettleFields: false,       // 银行卡其他字段是否显示（上传银行卡解析后=true）
      showBusinessSection: false,    // 经营信息模块是否显示（银行卡信息填完后=true）
      showStoreSection: false,       // 店铺照片模块是否显示（经营信息填完后=true）
    };
  },
  onLoad(options) {
    this.checkIPhoneX();
    this.initNavBar();
    this.initAddressData();
    this.initFormData();
    this.loadMccData();
    this.loadWxAipayMccData();  // 加载微信支付宝MCC数据
    this.loadYlMccData();       // 加载银联MCC数据
    this.loadRegionData();
    // 加载费率配置
    this.loadFeeRateConfig();

    // ========== 设置 MCC 默认值 ==========
    this.formData.mcc = '5651';
    this.formData.wxAipayMcc = '5699';
    this.formData.ylMcc = '5699';

    if (options && options.type) {
      this.selectedType = options.type;
    }
    // 检查是否为编辑模式
    if (options && options.edit === 'true') {
      this.isEdit = true;
    }
    this.getMerchant();
  },
  computed: {
    needRegCapital() {
      // 国营企业、私营企业、外资企业、事业单位、其他、集体经济必填
      const needCapitalTypes = ["2", "3", "4", "7", "6"];
      return needCapitalTypes.includes(this.formData.entType);
    },
    isOpenLicenceNoRequired() {
      // 需要填写基本存款账户编号的省份
      const requiredProvinces = [
        '江苏省', '浙江省', '湖南省', '湖北省', '云南省', '贵州省',
        '陕西省', '河南省', '吉林省', '黑龙江省', '福建省', '海南省',
        '重庆市', '青海省', '宁夏回族自治区'
      ];
      // 检查注册区域
      const regProvince = this.regRegion && this.regRegion[0] ? this.regRegion[0] : '';
      // 检查经营区域
      const bizProvince = this.region && this.region[0] ? this.region[0] : '';
      return requiredProvinces.includes(regProvince) || requiredProvinces.includes(bizProvince);
    },
    // ========== 渐进式表单模块完成状态 ==========
    isBranchNameLong() {
      const name = this.formData.cardInfo.branchName || this.formData.cardInfo.branchCode || '';
      return name.length > 15;
    },
    isLicenseCompleted() {
      // 营业执照信息完成判断（shortName在经营信息模块，不在此处判断）
      const fd = this.formData;
      const licenseValid = fd.licenseValidityType === '1' || fd.licenseEndDate;
      const result = !!(this.licensePic && fd.regName && fd.entType &&
        fd.licenseCode && fd.licenseBeginDate && licenseValid &&
        fd.foundDate && this.regRegionText && fd.regDetail);
      // 调试日志
      console.log('[isLicenseCompleted]', {
        licensePic: !!this.licensePic,
        regName: !!fd.regName,
        entType: !!fd.entType,
        licenseCode: !!fd.licenseCode,
        licenseBeginDate: !!fd.licenseBeginDate,
        licenseValid,
        foundDate: !!fd.foundDate,
        regRegionText: !!this.regRegionText,
        regDetail: !!fd.regDetail,
        result
      });
      return result;
    },
    isLegalCompleted() {
      // 法人信息完成判断
      const fd = this.formData;
      const certValid = fd.legalCertValidityType === '1' || fd.legalCertEndDate;
      return !!(this.legalCertFrontPic && this.legalCertBackPic &&
        fd.legalName && fd.legalCertNo && fd.legalCertBeginDate && certValid && fd.legalAddr);
    },
    isSettleCompleted() {
      // 银行卡信息完成判断（包含取现类型）
      const ci = this.formData.cardInfo;
      return !!(this.bankCardPic && ci.cardName && ci.cardNo && this.bankRegionText && ci.branchCode && this.cashConfig.cash_type);
    },
    isBusinessCompleted() {
      // 经营信息完成判断
      const fd = this.formData;
      return !!(fd.contactMobileNo && fd.contactEmail && fd.mcc && fd.wxAipayMcc && fd.ylMcc && this.regionText && fd.detailAddr);
    },
  },
  watch: {
    // 监听表单字段变化，自动清除对应的错误状态
    'formData.regName'(newVal) {
      this.clearFieldError('regName');
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // shortName 在下方有完整的 watch 处理（包含自动赋值到 receiptName）
    'formData.mcc'() { this.clearFieldError('mcc'); },
    'formData.sceneType'() { this.clearFieldError('sceneType'); },
    'formData.receiptName'() { this.clearFieldError('receiptName'); },
    'formData.busiType'() { this.clearFieldError('busiType'); },
    'formData.entType'() { this.clearFieldError('entType'); },
    'formData.licenseCode'() { this.clearFieldError('licenseCode'); },
    'formData.licenseValidityType'() { this.clearFieldError('licenseValidityType'); },
    'formData.licenseBeginDate'() { this.clearFieldError('licenseBeginDate'); },
    'formData.licenseEndDate'() { this.clearFieldError('licenseEndDate'); },
    'formData.foundDate'() { this.clearFieldError('foundDate'); },
    'formData.regCapital'() { this.clearFieldError('regCapital'); },
    'formData.regDistrictId'() { this.clearFieldError('regDistrictId'); },
    'formData.regDetail'() { this.clearFieldError('regDetail'); },
    'formData.districtId'() { this.clearFieldError('districtId'); },
    'formData.detailAddr'() { this.clearFieldError('detailAddr'); },
    // legalName 在下方有完整的 watch 处理（包含自动赋值到 contactName）
    'formData.legalCertNo'() { this.clearFieldError('legalCertNo'); this.syncDerivedFields(); },
    'formData.legalCertType'() { this.clearFieldError('legalCertType'); this.syncDerivedFields(); },
    'formData.legalAddr'() { this.clearFieldError('legalAddr'); },
    'formData.legalCertBeginDate'() { this.clearFieldError('legalCertBeginDate'); this.syncDerivedFields(); },
    'formData.legalCertEndDate'() { this.clearFieldError('legalCertEndDate'); this.syncDerivedFields(); },
    'formData.legalCertValidityType'() { this.clearFieldError('legalCertValidityType'); this.syncDerivedFields(); },
    // contactMobileNo 在下方有完整的 watch 处理（包含自动赋值到 legalMobileNo, servicePhone）
    'formData.contactEmail'() { this.clearFieldError('contactEmail'); },
    'formData.loginName'() { this.clearFieldError('loginName'); },
    'formData.cardInfo.cardType'(newVal) {
      this.clearFieldError('cardType');
      // 切换账户类型时，银行卡照片自动同步到对应字段（由 syncDerivedFields 统一处理）
      this.syncDerivedFields();
    },
    'formData.cardInfo.cardName'() { this.clearFieldError('cardName'); },
    'formData.cardInfo.cardNo'() { this.clearFieldError('cardNo'); },
    'formData.cardInfo.branchCode'() { this.clearFieldError('branchCode'); },
    'formData.cardInfo.certNo'() { this.clearFieldError('certNo'); },
    'formData.cardInfo.certBeginDate'() { this.clearFieldError('certBeginDate'); },
    'formData.cardInfo.certEndDate'() { this.clearFieldError('certEndDate'); },
    'formData.cardInfo.certValidityType'() { this.clearFieldError('certValidityType'); },
    'formData.cardInfo.mp'() { this.clearFieldError('mp'); },
    'formData.openLicenceNo'() { this.clearFieldError('openLicenceNo'); },
    // 监听图片字段
    licensePic() { this.clearFieldError('licensePic'); },
    legalCertFrontPic() { this.clearFieldError('legalCertFrontPic'); this.syncDerivedFields(); },
    legalCertBackPic() { this.clearFieldError('legalCertBackPic'); this.syncDerivedFields(); },
    bankCardPic(newVal) {
      this.clearFieldError('bankCardPic');
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    regAcctPic() { this.clearFieldError('regAcctPic'); },
    settleCertFrontPic() { this.clearFieldError('settleCertFrontPic'); },
    settleCertBackPic() { this.clearFieldError('settleCertBackPic'); },
    authEntrustPic() { this.clearFieldError('authEntrustPic'); },
    // 监听商户类型
    selectedType() { this.clearFieldError('selectedType'); },
    // 监听结算周期变化，自动更新费率
    'settleConfig.settle_cycle'(newVal) {
      if (this.feeRateConfig.settle && this.feeRateConfig.settle[newVal]) {
        const config = this.feeRateConfig.settle[newVal];
        this.settleConfig.fixed_ratio = config.feeRate;
        this.settleConfig.constant_amt = config.fixedAmt;
        console.log(`[费率联动] 结算周期=${newVal}, 费率=${config.feeRate}`);
      }
    },
    // 监听取现类型变化，自动更新费率
    'cashConfig.cash_type'(newVal) {
      if (this.feeRateConfig.cash && this.feeRateConfig.cash[newVal]) {
        const config = this.feeRateConfig.cash[newVal];
        this.cashConfig.fee_rate = config.feeRate;
        this.cashConfig.fix_amt = config.fixedAmt;
        console.log(`[费率联动] 取现类型=${newVal}, 费率=${config.feeRate}`);
      }
    },
    // ========== 隐藏字段自动赋值 ==========
    // 商户简称 → 小票名称（仅新增模式或目标字段为空时）
    'formData.shortName': {
      handler(val) {
        this.clearFieldError('shortName');
        if (val) {
          this.syncDerivedFields();
        }
      },
      immediate: true
    },
    // 法人姓名 → 联系人姓名（仅新增模式或目标字段为空时）
    'formData.legalName': {
      handler(val) {
        this.clearFieldError('legalName');
        if (val) {
          this.syncDerivedFields();
        }
      },
      immediate: true
    },
    // 联系人手机号 → 法人手机号、客服电话（直接同步）
    'formData.contactMobileNo': {
      handler(val) {
        this.clearFieldError('contactMobileNo');
        if (val) {
          this.syncDerivedFields();
        }
      },
      immediate: true
    },
    // ========== 渐进式表单状态监听 ==========
    isLicenseCompleted(val) {
      if (val && !this.showLegalSection) {
        this.showLegalSection = true;
      }
    },
    isLegalCompleted(val) {
      if (val && !this.showSettleSection) {
        this.showSettleSection = true;
      }
    },
    isSettleCompleted(val) {
      if (val && !this.showBusinessSection) {
        this.showBusinessSection = true;
      }
    },
    isBusinessCompleted(val) {
      if (val && !this.showStoreSection) {
        this.showStoreSection = true;
      }
    },
  },
  methods: {
    markTouched(field) {
      if (field && Object.prototype.hasOwnProperty.call(this, field)) {
        this[field] = true;
      }
    },
    markTouchedAndSync(field) {
      this.markTouched(field);
      this.syncDerivedFields();
    },
    markTouchedAndForceSync(field) {
      this.markTouched(field);
      this.syncDerivedFields(true);
    },
    // 统一自动赋值（编辑/新增一致），并尊重手动修改
    syncDerivedFields(force = false) {
      const fd = this.formData;
      const ci = this.formData.cardInfo;
      const cardType = ci.cardType;

      // 商户简称 → 小票名称
      if (fd.shortName && (force || (!this.touchedReceiptName &&
          (this.touchedShortName || !fd.receiptName)))) {
        fd.receiptName = fd.shortName;
      }

      // 法人姓名 → 联系人姓名
      if (fd.legalName && (force || (!this.touchedContactName &&
          (this.touchedLegalName || !fd.contactName)))) {
        fd.contactName = fd.legalName;
      }

      // 联系人手机号 → 法人手机号、客服电话
      if (fd.contactMobileNo) {
        if (force || (!this.touchedLegalMobileNo &&
            (this.touchedContactMobileNo || !fd.legalMobileNo))) {
          fd.legalMobileNo = fd.contactMobileNo;
        }
        if (force || (!this.touchedServicePhone &&
            (this.touchedContactMobileNo || !fd.servicePhone))) {
          fd.servicePhone = fd.contactMobileNo;
        }
      }

      if (cardType === '0') {
        // 对公账户：银行账户名 = 商户名称
        if (fd.regName && (force || (!this.touchedCardName &&
            (this.touchedRegName || this.touchedCardType || !ci.cardName)))) {
          ci.cardName = fd.regName;
        }

        // 对公账户：银行卡照片 → 开户许可证（尊重手动上传）
        if (this.bankCardPic && (force || (!this.touchedRegAcctPic &&
            (this.touchedBankCardPic || this.touchedCardType || !this.regAcctPic)))) {
          this.regAcctPic = this.bankCardPic;
        }
      } else if (cardType === '1') {
        // 对私法人：银行账户名 = 法人姓名
        if (fd.legalName && (force || (!this.touchedCardName &&
            (this.touchedLegalName || this.touchedCardType || !ci.cardName)))) {
          ci.cardName = fd.legalName;
        }

        // 法人证件信息 → 持卡人证件信息
        if (fd.legalCertType && (force || (!this.touchedCardCertType &&
            (this.touchedLegalCertType || this.touchedCardType || !ci.certType)))) {
          ci.certType = fd.legalCertType;
          this.certTypeIndex = this.certTypeValues.indexOf(ci.certType);
        }
        if (fd.legalCertNo && (force || (!this.touchedCardCertNo &&
            (this.touchedLegalCertNo || this.touchedCardType || !ci.certNo)))) {
          ci.certNo = fd.legalCertNo;
        }
        if (fd.legalCertValidityType && (force || (!this.touchedCardCertValidityType &&
            (this.touchedLegalCertValidityType || this.touchedCardType || !ci.certValidityType)))) {
          ci.certValidityType = fd.legalCertValidityType;
          this.certValidityTypeIndex = this.certValidityTypeValues.indexOf(ci.certValidityType);
          if (ci.certValidityType === '1' && !this.touchedCardCertEndDate) {
            ci.certEndDate = '';
          }
        }
        if (fd.legalCertBeginDate && (force || (!this.touchedCardCertBeginDate &&
            (this.touchedLegalCertBeginDate || this.touchedCardType || !ci.certBeginDate)))) {
          ci.certBeginDate = fd.legalCertBeginDate;
        }
        if (fd.legalCertEndDate && (force || (!this.touchedCardCertEndDate &&
            (this.touchedLegalCertEndDate || this.touchedCardType || !ci.certEndDate)))) {
          ci.certEndDate = fd.legalCertEndDate;
        }

        // 法人身份证照片 → 持卡人身份证照片
        if (this.legalCertFrontPic && (force || (!this.touchedSettleCertFrontPic &&
            (this.touchedLegalCertFrontPic || this.touchedCardType || !this.settleCertFrontPic)))) {
          this.settleCertFrontPic = this.legalCertFrontPic;
        }
        if (this.legalCertBackPic && (force || (!this.touchedSettleCertBackPic &&
            (this.touchedLegalCertBackPic || this.touchedCardType || !this.settleCertBackPic)))) {
          this.settleCertBackPic = this.legalCertBackPic;
        }
      } else if (cardType === '2') {
        // 对私非法人：默认清空账户名（用户可再手动填写）
        if (!this.touchedCardName && this.touchedCardType) {
          ci.cardName = '';
        }
      }
    },
    // 判断文本是否过长需要滚动/动画
    isTextLong(text, limit) {
      return text && String(text).length > limit;
    },
    // MCC 激活状态判断，避免在模板中直接使用 ['key']
    isMccActive(item) {
      return this.tempMcc === item['HFMCC code'];
    },
    isWxAipayMccActive(item) {
      return this.tempWxAipayMcc === item['MCC码'];
    },
    isYlMccActive(item) {
      return this.tempYlMcc === item['MCC码'];
    },
    // ========== 联行号选择 ==========
    async openBankBranchPicker() {
      const result = await this.$refs.bankBranchPicker.open();
      if (result) {
        this.formData.cardInfo.branchCode = result.branchCode;
        this.formData.cardInfo.branchName = result.branchName;
        this.formData.cardInfo.bankCode = result.bankCode;
        this.formData.cardInfo.bankName = result.bankName;
        this.clearFieldError('branchCode');
      }
    },

    // 根据联行号查询银行名称（编辑模式回显用）
    async loadBranchName(branchCode) {
      try {
        const res = await this.$get(`/bank/branch/${branchCode}`, {}, { showLoading: false });
        if (res.code === 200 && res.data) {
          this.formData.cardInfo.branchName = res.data.branchName;
          this.formData.cardInfo.bankCode = res.data.bankCode;
          this.formData.cardInfo.bankName = res.data.bankName;
        }
      } catch (e) {
        console.error('[联行号] 查询银行名称失败:', e);
      }
    },

    // ========== 费率配置加载 ==========
    loadFeeRateConfig() {
      this.$get('/api/merchant/fee-rate-config', { merchantType: 'ENTERPRISE' }).then(res => {
        if (res.code === 200 && res.data) {
          this.feeRateConfig = res.data;
          console.log('[费率配置] 加载成功:', this.feeRateConfig);
          // 根据当前周期设置初始费率
          this.updateSettleFeeRate();
          this.updateCashFeeRate();
        }
      }).catch(e => {
        console.error('[费率配置] 加载失败，使用默认值:', e);
        this.feeRateConfig = {
          settle: {
            T1: { feeRate: "0.00", fixedAmt: "0.00" },
            D1: { feeRate: "0.05", fixedAmt: "0.00" },
            TS: { feeRate: "0.05", fixedAmt: "0.00" },
          },
          cash: {
            T1: { feeRate: "0.00", fixedAmt: "0.00" },
            D1: { feeRate: "0.05", fixedAmt: "0.00" },
            D0: { feeRate: "0.10", fixedAmt: "0.00" },
            DM: { feeRate: "0.10", fixedAmt: "0.00" },
          }
        };
      });
    },
    // 更新结算费率
    updateSettleFeeRate() {
      const cycle = this.settleConfig.settle_cycle;
      if (this.feeRateConfig.settle && this.feeRateConfig.settle[cycle]) {
        const config = this.feeRateConfig.settle[cycle];
        this.settleConfig.fixed_ratio = config.feeRate;
        this.settleConfig.constant_amt = config.fixedAmt;
      }
    },
    // 更新取现费率
    updateCashFeeRate() {
      const type = this.cashConfig.cash_type;
      if (this.feeRateConfig.cash && this.feeRateConfig.cash[type]) {
        const config = this.feeRateConfig.cash[type];
        this.cashConfig.fee_rate = config.feeRate;
        this.cashConfig.fix_amt = config.fixedAmt;
      }
    },

    // 显示基本存款账户编号提示
    showOpenLicenceNoTip() {
      uni.showModal({
        title: '填写说明',
        content: '基本存款账户信息请填写基本存款账户编号；开户许可证请填写核准号。\n\n当注册地址或经营地址为如下地区时必填：江苏省、浙江省、湖南省、湖北省、云南省、贵州省、陕西省、河南省、吉林省、黑龙江省、福建省、海南省、重庆市、青海省、宁夏回族自治区',
        showCancel: false,
        confirmText: '我知道了'
      });
    },
    // 显示编辑弹窗
    showEditDialog(field, title, value) {
      this.editDialogField = field;
      this.editDialogTitle = title;
      this.editDialogValue = value || '';
      this.$refs.editPopup.open();
    },
    // 确认编辑
    confirmEdit() {
      this.formData[this.editDialogField] = this.editDialogValue;
      if (this.editDialogField === 'regName') {
        this.markTouchedAndForceSync('touchedRegName');
      } else if (this.editDialogField === 'detailAddr') {
        this.markTouchedAndForceSync('touchedDetailAddr');
      } else if (this.editDialogField === 'receiptName') {
        this.markTouched('touchedReceiptName');
      }
      this.$refs.editPopup.close();
    },
    // 取消编辑
    cancelEdit() {
      this.$refs.editPopup.close();
    },
    getMerchant() {
      this.$get('/merchant/onboard/getMerchant?type=' + this.selectedType.toUpperCase()).then(res => {
        if (res.code === 200) {
          const data = res.data;
          console.log('getMerchant 返回数据:', data);
          console.log('huifuId:', data?.huifuId);
          if (data) {
            // 保存汇付ID用于编辑模式提交
            if (data.huifuId) {
              this.huifuId = data.huifuId;
            }
            if (data.detail && data.detail.payload) {
              const payload = data.detail.payload;

              // 日期格式转换函数：20260102 -> 2026-01-02，202601 -> 2026-01
              const formatDateForDisplay = (dateStr) => {
                if (!dateStr) return '';
                if (dateStr.length === 8) {
                  return `${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}-${dateStr.substring(6, 8)}`;
                }
                if (dateStr.length === 6) {
                  return `${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}`;
                }
                return dateStr;
              };

              // 注意：payload 中的字段是驼峰命名，不是下划线命名
              // 选项类字段严格匹配：值必须在选项列表中，否则不加载，让用户自己选择
              const validOrEmpty = (val, validValues) => {
                return val && validValues.indexOf(val) >= 0 ? val : '';
              };
              // 数值类字段验证：必须是合法数字，否则不加载
              const validNumber = (val) => {
                if (!val) return '';
                return /^[\d]+(\.[\d]+)?$/.test(val) ? val : '';
              };

              // 解析 cardInfo
              const parsedCardInfo = payload.cardInfo
                ? (typeof payload.cardInfo === 'string' ? JSON.parse(payload.cardInfo) : payload.cardInfo)
                : this.formData.cardInfo;

              this.formData = {
                ...this.formData,
                regName: payload.regName || '',
                shortName: payload.shortName || '',
                // 隐藏字段：小票名称，默认=商户简称
                receiptName: payload.receiptName || payload.shortName || '',
                merEnName: payload.merEnName || '',
                entType: validOrEmpty(payload.entType, this.entTypeValues),
                // 隐藏字段：经营类型，默认=1（实体经营）
                busiType: validOrEmpty(payload.busiType, this.busiTypeValues) || '1',
                mcc: payload.mcc || '',
                wxAipayMcc: payload.wxAipayMcc || '',
                ylMcc: payload.ylMcc || '',
                // 隐藏字段：场景类型，默认=OFFLINE
                sceneType: validOrEmpty(payload.sceneType, this.sceneTypeValues) || 'OFFLINE',
                licenseCode: payload.licenseCode || '',
                licenseType: validOrEmpty(payload.licenseType, this.licenseTypeValues) || 'NATIONAL_LEGAL_MERGE',
                licenseValidityType: validOrEmpty(payload.licenseValidityType, this.licenseValidityValues) || '0',
                licenseBeginDate: formatDateForDisplay(payload.licenseBeginDate),
                licenseEndDate: formatDateForDisplay(payload.licenseEndDate),
                foundDate: formatDateForDisplay(payload.foundDate),
                regCapital: validNumber(payload.regCapital),
                businessScope: payload.businessScope || '',
                regDetail: payload.regDetail || '',
                detailAddr: payload.detailAddr || '',
                provId: payload.provId || '',
                areaId: payload.areaId || '',
                districtId: payload.districtId || '',
                regProvId: payload.regProvId || '',
                regAreaId: payload.regAreaId || '',
                regDistrictId: payload.regDistrictId || '',
                legalName: payload.legalName || '',
                legalCertType: validOrEmpty(payload.legalCertType, this.legalCertTypeValues) || '00',
                legalCertNo: payload.legalCertNo || '',
                legalCertValidityType: validOrEmpty(payload.legalCertValidityType, this.legalCertValidityValues) || '0',
                legalCertBeginDate: formatDateForDisplay(payload.legalCertBeginDate),
                legalCertEndDate: formatDateForDisplay(payload.legalCertEndDate),
                legalAddr: payload.legalAddr || '',
                // 隐藏字段：法人手机号，始终=联系人手机号
                legalMobileNo: payload.contactMobileNo || '',
                // 隐藏字段：联系人姓名，默认=法人姓名
                contactName: payload.contactName || payload.legalName || '',
                contactMobileNo: payload.contactMobileNo || '',
                contactEmail: payload.contactEmail || '',
                // 隐藏字段：管理员账号，默认=联系人手机号
                loginName: payload.loginName || payload.contactMobileNo || '',
                // 隐藏字段：客服电话，始终=联系人手机号
                servicePhone: payload.contactMobileNo || '',
                // 隐藏字段：商户通知方式，默认=A
                smsSendFlag: validOrEmpty(payload.smsSendFlag, this.smsSendFlagValues) || 'A',
                openLicenceNo: payload.openLicenceNo || '',
                cardInfo: {
                  ...parsedCardInfo,
                  cardType: validOrEmpty(parsedCardInfo.cardType, this.cardTypeValues),
                  certType: validOrEmpty(parsedCardInfo.certType, this.certTypeValues),
                  certValidityType: validOrEmpty(parsedCardInfo.certValidityType, this.certValidityTypeValues),
                }
              };

              // ========== 设置 picker 索引（仅在值匹配时设置）==========
              // 公司类型
              if (this.formData.entType) {
                this.entTypeIndex = this.entTypeValues.indexOf(this.formData.entType);
              }
              // 经营类型
              if (this.formData.busiType) {
                this.busiTypeIndex = this.busiTypeValues.indexOf(this.formData.busiType);
              }
              // 场景类型
              if (this.formData.sceneType) {
                this.sceneTypeIndex = this.sceneTypeValues.indexOf(this.formData.sceneType);
              }
              // 证照类型
              if (this.formData.licenseType) {
                this.licenseTypeIndex = this.licenseTypeValues.indexOf(this.formData.licenseType);
              }
              // 证件有效期类型（营业执照）
              if (this.formData.licenseValidityType) {
                this.licenseValidityIndex = this.licenseValidityValues.indexOf(this.formData.licenseValidityType);
              }
              // 法人证件类型
              if (this.formData.legalCertType) {
                this.legalCertTypeIndex = this.legalCertTypeValues.indexOf(this.formData.legalCertType);
              }
              // 法人证件有效期类型
              if (this.formData.legalCertValidityType) {
                this.legalCertValidityIndex = this.legalCertValidityValues.indexOf(this.formData.legalCertValidityType);
              }
              // 商户通知方式
              if (this.formData.smsSendFlag) {
                this.smsSendFlagIndex = this.smsSendFlagValues.indexOf(this.formData.smsSendFlag);
              }
              // 银行账户类型
              if (this.formData.cardInfo.cardType) {
                this.cardTypeIndex = this.cardTypeValues.indexOf(this.formData.cardInfo.cardType);
              }
              // 持卡人证件类型
              if (this.formData.cardInfo.certType) {
                this.certTypeIndex = this.certTypeValues.indexOf(this.formData.cardInfo.certType);
              }
              // 持卡人证件有效期类型
              if (this.formData.cardInfo.certValidityType) {
                this.certValidityTypeIndex = this.certValidityTypeValues.indexOf(this.formData.cardInfo.certValidityType);
              }

              // ========== 银行卡信息日期格式化 ==========
              if (this.formData.cardInfo) {
                if (this.formData.cardInfo.certBeginDate) {
                  this.formData.cardInfo.certBeginDate = formatDateForDisplay(this.formData.cardInfo.certBeginDate);
                }
                if (this.formData.cardInfo.certEndDate) {
                  this.formData.cardInfo.certEndDate = formatDateForDisplay(this.formData.cardInfo.certEndDate);
                }
                // 如果有联行号但没有联行名称，查询联行名称用于显示
                if (this.formData.cardInfo.branchCode && !this.formData.cardInfo.branchName) {
                  this.loadBranchName(this.formData.cardInfo.branchCode);
                }
              }

              // ========== MCC 待处理编码 ==========
              if (this.formData.mcc) {
                this.tempMcc = this.formData.mcc;
                this.pendingMcc = this.formData.mcc;
              }
              if (this.formData.wxAipayMcc) {
                this.tempWxAipayMcc = this.formData.wxAipayMcc;
                this.pendingWxAipayMcc = this.formData.wxAipayMcc;
              }
              if (this.formData.ylMcc) {
                this.tempYlMcc = this.formData.ylMcc;
                this.pendingYlMcc = this.formData.ylMcc;
              }
              // 尝试立即解析
              this.resolvePendingMcc();
              this.resolvePendingWxAipayMcc();
              this.resolvePendingYlMcc();

              // ========== 区域待处理编码 ==========
              // 经营区域
              if (payload.provId && payload.areaId) {
                this.pendingRegionCodes = {
                  provId: payload.provId,
                  areaId: payload.areaId,
                  districtId: payload.districtId || ''
                };
              }
              // 注册区域
              if (payload.regProvId && payload.regAreaId) {
                this.pendingRegRegionCodes = {
                  provId: payload.regProvId,
                  areaId: payload.regAreaId,
                  districtId: payload.regDistrictId || ''
                };
              }
              // 银行所在区域
              if (this.formData.cardInfo && this.formData.cardInfo.provId && this.formData.cardInfo.areaId) {
                this.pendingBankRegionCodes = {
                  provId: this.formData.cardInfo.provId,
                  areaId: this.formData.cardInfo.areaId
                };
              }
              // 尝试立即解析
              this.resolvePendingRegionCodes();

              this.region = payload.region || [payload.provId || '', payload.areaId || '', payload.districtId || ''];
              this.regRegion = payload.regRegion || [payload.regProvId || '', payload.regAreaId || '', payload.regDistrictId || ''];
              this.cardRegion = payload.cardRegion || [];
              this.formData.applyNo = data.applyNo;

              // ========== 受益人信息 ==========
              if (payload.beneficiaryList) {
                const list = typeof payload.beneficiaryList === 'string'
                  ? JSON.parse(payload.beneficiaryList)
                  : payload.beneficiaryList;
                if (Array.isArray(list)) {
                  this.beneficiaryList = list.map(item => ({
                    ...item,
                    bo_date_start: formatDateForDisplay(item.bo_date_start),
                    bo_deadline: formatDateForDisplay(item.bo_deadline)
                  }));
                }
              }

              // ========== 结算配置 ==========
              if (payload.settleConfig) {
                const settleConfig = typeof payload.settleConfig === 'string'
                  ? JSON.parse(payload.settleConfig)
                  : payload.settleConfig;
                this.settleConfig = {
                  ...this.settleConfig,
                  ...settleConfig
                };
                // 设置结算周期显示文本
                if (settleConfig.settle_cycle) {
                  const cycleOption = this.settleCycleOptions.find(opt => opt.value === settleConfig.settle_cycle);
                  if (cycleOption) {
                    this.settleCycleText = cycleOption.text;
                  }
                }
              }

              // ========== 取现配置 ==========
              if (payload.cashConfig) {
                let cashConfigData = payload.cashConfig;
                if (typeof cashConfigData === 'string') {
                  cashConfigData = JSON.parse(cashConfigData);
                }
                // cashConfig 是数组格式，取第一个
                if (Array.isArray(cashConfigData) && cashConfigData.length > 0) {
                  this.cashConfig = {
                    ...this.cashConfig,
                    ...cashConfigData[0]
                  };
                }
                // 设置取现类型显示文本
                if (this.cashConfig.cash_type) {
                  const typeOption = this.cashTypeOptions.find(opt => opt.value === this.cashConfig.cash_type);
                  if (typeOption) {
                    this.cashTypeText = typeOption.text;
                  }
                }
              }

              // 图片
              this.licensePic = payload.licensePic || ''
              this.legalCertFrontPic = payload.legalCertFrontPic || ''
              this.legalCertBackPic = payload.legalCertBackPic || ''
              this.idCardFrontPic = payload.legalCertFrontPic || ''
              this.idCardBackPic = payload.legalCertBackPic || ''
              this.bankCardPic = payload.settleCardFrontPic || ''
              this.settleCertFrontPic = payload.settleCertFrontPic || ''
              this.settleCertBackPic = payload.settleCertBackPic || ''
              this.authEntrustPic = payload.authEntrustPic || ''
              this.regAcctPic = payload.regAcctPic || ''

              // 店铺照片（同时设置 storePhotos 和 formData）
              if (payload.storeHeaderPic) {
                const headerPhoto = this.storePhotos.find(p => p.field === 'storeHeaderPic');
                if (headerPhoto) headerPhoto.url = payload.storeHeaderPic;
                this.formData.storeHeaderPic = payload.storeHeaderPic;
              }
              if (payload.storeIndoorPic) {
                const indoorPhoto = this.storePhotos.find(p => p.field === 'storeIndoorPic');
                if (indoorPhoto) indoorPhoto.url = payload.storeIndoorPic;
                this.formData.storeIndoorPic = payload.storeIndoorPic;
              }
              if (payload.storeCashierDeskPic) {
                const cashierPhoto = this.storePhotos.find(p => p.field === 'storeCashierDeskPic');
                if (cashierPhoto) cashierPhoto.url = payload.storeCashierDeskPic;
                this.formData.storeCashierDeskPic = payload.storeCashierDeskPic;
              }

              // 编辑模式：补齐自动赋值字段（与新增一致）
              this.syncDerivedFields();

              // ========== 编辑模式：显示所有模块 ==========
              this.showLicenseFields = true;
              this.showLegalSection = true;
              this.showLegalFields = true;
              this.showSettleSection = true;
              this.showSettleFields = true;
              this.showBusinessSection = true;
              this.showStoreSection = true;

              // ========== 银行账户名默认值（编辑模式，如果为空则根据账户类型设置）==========
              if (!this.formData.cardInfo.cardName) {
                if (this.formData.cardInfo.cardType === '0') {
                  // 对公账户：银行账户名 = 商户名称
                  this.formData.cardInfo.cardName = this.formData.regName || '';
                } else if (this.formData.cardInfo.cardType === '1') {
                  // 对私法人：银行账户名 = 法人姓名
                  this.formData.cardInfo.cardName = this.formData.legalName || '';
                }
              }
            }
          }
        }
      })
    },

    // 加载MCC数据
    loadMccData() {
      if (this.mccList.length > 0) {
        this.resolvePendingMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.mccList = res.data;
            this.filteredMccList = [...res.data];
            this.resolvePendingMcc();
          } else {
            console.error('加载MCC数据失败，状态码:', res.statusCode);
          }
        },
        fail: (err) => {
          console.error('加载MCC数据失败:', err);
        }
      });
    },

    // 加载微信支付宝类目数据
    loadWxAipayMccData() {
      if (this.wxAipayMccList.length > 0) {
        this.resolvePendingWxAipayMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/wx-zfb-mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.wxAipayMccList = res.data;
            this.filteredWxAipayMccList = [...res.data];
            this.resolvePendingWxAipayMcc();
          } else {
            console.error('加载微信支付宝类目数据失败，状态码:', res.statusCode);
          }
        },
        fail: (err) => {
          console.error('加载微信支付宝类目数据失败:', err);
        }
      });
    },

    // 加载银联银行卡类目数据
    loadYlMccData() {
      if (this.ylMccList.length > 0) {
        this.resolvePendingYlMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/yl-mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.ylMccList = res.data;
            this.filteredYlMccList = [...res.data];
            this.resolvePendingYlMcc();
          } else {
            console.error('加载银联银行卡类目数据失败，状态码:', res.statusCode);
          }
        },
        fail: (err) => {
          console.error('加载银联银行卡类目数据失败:', err);
        }
      });
    },

    // 加载地区数据
    loadRegionData() {
      if (this.regionData && Object.keys(this.regionData).length > 0) {
        this.resolvePendingRegionCodes();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/region.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.regionData = res.data;
            this.resolvePendingRegionCodes();
          } else {
            console.error('加载地区数据失败，状态码:', res.statusCode);
          }
        },
        fail: (err) => {
          console.error('加载地区数据失败:', err);
        }
      });
    },

    // ========== 待处理编码解析方法 ==========
    // 根据编码查找地区名称
    findRegionNamesByCode(provId, areaId, districtId) {
      if (!this.regionData || Object.keys(this.regionData).length === 0) return null;

      for (const [provinceName, provinceData] of Object.entries(this.regionData)) {
        if (provinceData.val === provId) {
          const result = { province: provinceName, city: '', district: '' };
          if (provinceData.items) {
            for (const [cityName, cityData] of Object.entries(provinceData.items)) {
              if (cityData.val === areaId) {
                result.city = cityName;
                if (cityData.items && districtId) {
                  for (const [districtName, districtCode] of Object.entries(cityData.items)) {
                    if (districtCode === districtId) {
                      result.district = districtName;
                      break;
                    }
                  }
                }
                return result;
              }
            }
          }
          return result;
        }
      }
      return null;
    },

    resolvePendingMcc() {
      if (this.mccList.length === 0) return;
      // 如果有待处理的MCC，使用待处理的值；否则使用formData中的默认值
      const mccToResolve = this.pendingMcc || this.formData.mcc;
      if (mccToResolve) {
        const selectedItem = this.mccList.find(item => item['HFMCC code'] === mccToResolve);
        if (selectedItem) {
          this.mccText = selectedItem['HFMCC名称'];
        }
      }
      this.pendingMcc = null;
    },

    resolvePendingWxAipayMcc() {
      if (this.wxAipayMccList.length === 0) return;
      // 如果有待处理的MCC，使用待处理的值；否则使用formData中的默认值
      const mccToResolve = this.pendingWxAipayMcc || this.formData.wxAipayMcc;
      if (mccToResolve) {
        const selectedItem = this.wxAipayMccList.find(item => item['MCC码'] === mccToResolve);
        if (selectedItem) {
          this.wxAipayMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
        }
      }
      this.pendingWxAipayMcc = null;
    },

    resolvePendingYlMcc() {
      if (this.ylMccList.length === 0) return;
      // 如果有待处理的MCC，使用待处理的值；否则使用formData中的默认值
      const mccToResolve = this.pendingYlMcc || this.formData.ylMcc;
      if (mccToResolve) {
        const selectedItem = this.ylMccList.find(item => item['MCC码'] === mccToResolve);
        if (selectedItem) {
          this.ylMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
        }
      }
      this.pendingYlMcc = null;
    },

    resolvePendingRegionCodes() {
      if (!this.regionData || Object.keys(this.regionData).length === 0) return;

      // 解析经营区域
      if (this.pendingRegionCodes) {
        const { provId, areaId, districtId } = this.pendingRegionCodes;
        const names = this.findRegionNamesByCode(provId, areaId, districtId);
        if (names) {
          this.tempRegion = {
            province: names.province, provinceCode: provId,
            city: names.city, cityCode: areaId,
            district: names.district, districtCode: districtId
          };
          this.regionText = `${names.province} / ${names.city}` + (names.district ? ` / ${names.district}` : '');
          this.region = [names.province, names.city, names.district];
        }
        this.pendingRegionCodes = null;
      }

      // 解析注册区域
      if (this.pendingRegRegionCodes) {
        const { provId, areaId, districtId } = this.pendingRegRegionCodes;
        const names = this.findRegionNamesByCode(provId, areaId, districtId);
        if (names) {
          this.tempRegRegion = {
            province: names.province, provinceCode: provId,
            city: names.city, cityCode: areaId,
            district: names.district, districtCode: districtId
          };
          this.regRegionText = `${names.province} / ${names.city}` + (names.district ? ` / ${names.district}` : '');
          this.regRegion = [names.province, names.city, names.district];
        }
        this.pendingRegRegionCodes = null;
      }

      // 解析银行所在区域
      if (this.pendingBankRegionCodes) {
        const { provId, areaId } = this.pendingBankRegionCodes;
        const names = this.findRegionNamesByCode(provId, areaId, null);
        if (names) {
          this.tempBankRegion = {
            province: names.province, provinceCode: provId,
            city: names.city, cityCode: areaId
          };
          this.bankRegionText = `${names.province} / ${names.city}`;
        }
        this.pendingBankRegionCodes = null;
      }
    },

    // 经营类型选择变更
    onBusiTypeChange(e) {
      this.busiTypeIndex = e.detail.value;
      this.formData.busiType = this.busiTypeValues[e.detail.value];
    },

    // 结算周期选择变更
    onSettleCycleChange(e) {
      const index = e.detail.value;
      const selected = this.settleCycleOptions[index];
      this.settleConfig.settle_cycle = selected.value;
      this.settleCycleText = selected.text;
    },

    // 取现类型选择变更
    onCashTypeChange(e) {
      const index = e.detail.value;
      const selected = this.cashTypeOptions[index];
      this.cashConfig.cash_type = selected.value;
      this.cashTypeText = selected.text;
    },

    // ========== 受益人相关方法 ==========
    // 添加受益人
    addBeneficiary() {
      this.currentBeneficiaryIndex = -1;
      this.resetBeneficiaryForm();
      this.$refs.beneficiaryPopup.open();
    },

    // 编辑受益人
    editBeneficiary(index) {
      this.currentBeneficiaryIndex = index;
      const item = this.beneficiaryList[index];
      // 兼容旧数据：如果没有 bo_validity_type 字段，根据 bo_deadline 判断
      const validityType = item.bo_validity_type || (item.bo_deadline ? '0' : '0');
      this.beneficiaryForm = {
        ...item,
        bo_validity_type: validityType
      };
      this.boTypeIndex = this.boTypeValues.indexOf(item.bo_type);
      if (this.boTypeIndex < 0) this.boTypeIndex = 0;
      this.boModeIndex = this.boModeValues.indexOf(item.final_beneficiary_mode);
      if (this.boModeIndex < 0) this.boModeIndex = 0;
      this.boValidityTypeIndex = this.boValidityTypeValues.indexOf(validityType);
      if (this.boValidityTypeIndex < 0) this.boValidityTypeIndex = 0;
      this.$refs.beneficiaryPopup.open();
    },

    // 删除受益人
    deleteBeneficiary(index) {
      uni.showModal({
        title: '提示',
        content: '确定要删除该受益人吗？',
        success: (res) => {
          if (res.confirm) {
            this.beneficiaryList.splice(index, 1);
          }
        }
      });
    },

    // 重置受益人表单
    resetBeneficiaryForm() {
      this.beneficiaryForm = {
        bo_name: "",
        bo_type: "00",
        bo_no: "",
        bo_validity_type: "0",
        bo_date_start: "",
        bo_deadline: "",
        bo_address: "",
        bo_mobile_no: "",
        final_beneficiary_mode: "A01",
      };
      this.boTypeIndex = 0;
      this.boModeIndex = 0;
      this.boValidityTypeIndex = 0;
    },

    // 取消受益人编辑
    cancelBeneficiary() {
      this.$refs.beneficiaryPopup.close();
    },

    // 确认受益人
    confirmBeneficiary() {
      // 验证必填字段
      if (!this.beneficiaryForm.bo_name) {
        uni.showToast({ title: '请输入受益人名称', icon: 'none' });
        return;
      }
      if (!this.beneficiaryForm.bo_no) {
        uni.showToast({ title: '请输入证件号码', icon: 'none' });
        return;
      }
      if (!this.beneficiaryForm.bo_date_start) {
        uni.showToast({ title: '请选择证件有效期开始日期', icon: 'none' });
        return;
      }
      // 非长期有效时才校验结束日期
      if (this.beneficiaryForm.bo_validity_type === '0' && !this.beneficiaryForm.bo_deadline) {
        uni.showToast({ title: '请选择证件有效期结束日期', icon: 'none' });
        return;
      }
      if (!this.beneficiaryForm.bo_address) {
        uni.showToast({ title: '请输入受益人地址', icon: 'none' });
        return;
      }

      const formData = { ...this.beneficiaryForm };
      formData.bo_stat = "active";  // 新增的受益人默认有效

      if (this.currentBeneficiaryIndex >= 0) {
        // 编辑模式
        this.beneficiaryList.splice(this.currentBeneficiaryIndex, 1, formData);
      } else {
        // 新增模式
        this.beneficiaryList.push(formData);
      }

      this.$refs.beneficiaryPopup.close();
    },

    // 受益人证件类型变更
    onBoTypeChange(e) {
      const index = e.detail.value;
      this.boTypeIndex = index;
      this.beneficiaryForm.bo_type = this.boTypeValues[index];
    },

    // 受益人受益方式变更
    onBoModeChange(e) {
      const index = e.detail.value;
      this.boModeIndex = index;
      this.beneficiaryForm.final_beneficiary_mode = this.boModeValues[index];
    },

    // 受益人证件有效期类型变更
    onBoValidityTypeChange(e) {
      const index = e.detail.value;
      this.boValidityTypeIndex = index;
      this.beneficiaryForm.bo_validity_type = this.boValidityTypeValues[index];
      // 如果选择长期有效，清空截止日期
      if (this.beneficiaryForm.bo_validity_type === '1') {
        this.beneficiaryForm.bo_deadline = '';
      }
    },

    // 受益人证件有效期开始日期变更
    onBoDateStartChange(e) {
      this.beneficiaryForm.bo_date_start = e.detail.value;
    },

    // 受益人证件有效期结束日期变更
    onBoDeadlineChange(e) {
      this.beneficiaryForm.bo_deadline = e.detail.value;
    },

    // 搜索MCC
    searchMcc() {
      const keyword = this.mccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredMccList = this.mccList;
        return;
      }

      this.filteredMccList = this.mccList.filter(item =>
        item['HFMCC名称'].toLowerCase().includes(keyword) ||
        item['HFMCC code'].toLowerCase().includes(keyword) ||
        item['HFMCC大类名称'].toLowerCase().includes(keyword) ||
        item['HFMCC小类名称'].toLowerCase().includes(keyword)
      );
    },

    // 选择MCC
    selectMcc(item) {
      this.tempMcc = item['HFMCC code'];
    },

    // 打开MCC选择弹窗
    openMccPicker() {
      this.$refs.mccPopup.open('bottom');
    },

    // 关闭MCC选择弹窗
    closeMccPicker() {
      this.$refs.mccPopup.close();
    },

    // 确认MCC选择
    confirmMcc() {
      if (!this.tempMcc) {
        uni.showToast({
          title: '请选择所属行业',
          icon: 'none'
        });
        return;
      }

      const selectedItem = this.mccList.find(item => item['HFMCC code'] === this.tempMcc);
      if (selectedItem) {
        this.formData.mcc = selectedItem['HFMCC code'];
        this.mccText = selectedItem['HFMCC名称'];
      }

      this.closeMccPicker();
      this.mccSearchKeyword = '';
      this.filteredMccList = this.mccList;
    },

    // ========== 微信支付宝类目选择器相关方法 ==========
    // 搜索微信支付宝类目
    searchWxAipayMcc() {
      const keyword = this.wxAipayMccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredWxAipayMccList = this.wxAipayMccList;
        return;
      }

      this.filteredWxAipayMccList = this.wxAipayMccList.filter(item =>
        (item['MCC码'] || '').toLowerCase().includes(keyword) ||
        (item['类目Code'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目一级'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目二级'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目三级'] || '').toLowerCase().includes(keyword)
      );
    },

    // 选择微信支付宝类目
    selectWxAipayMcc(item) {
      this.tempWxAipayMcc = item['MCC码'];
    },

    // 打开微信支付宝类目选择弹窗
    openWxAipayMccPicker() {
      this.loadWxAipayMccData();
      this.$refs.wxAipayMccPopup.open('bottom');
    },

    // 关闭微信支付宝类目选择弹窗
    closeWxAipayMccPicker() {
      this.$refs.wxAipayMccPopup.close();
    },

    // 确认微信支付宝类目选择
    confirmWxAipayMcc() {
      if (!this.tempWxAipayMcc) {
        uni.showToast({
          title: '请选择微信支付宝类目',
          icon: 'none'
        });
        return;
      }

      const selectedItem = this.wxAipayMccList.find(item => item['MCC码'] === this.tempWxAipayMcc);
      if (selectedItem) {
        this.formData.wxAipayMcc = selectedItem['MCC码'];
        this.wxAipayMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
      }

      this.closeWxAipayMccPicker();
      this.wxAipayMccSearchKeyword = '';
      this.filteredWxAipayMccList = this.wxAipayMccList;
    },

    // ========== 银联银行卡类目选择器相关方法 ==========
    // 搜索银联银行卡类目
    searchYlMcc() {
      const keyword = this.ylMccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredYlMccList = this.ylMccList;
        return;
      }

      this.filteredYlMccList = this.ylMccList.filter(item =>
        (item['MCC码'] || '').toLowerCase().includes(keyword) ||
        (item['类目CODE'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目一级'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目二级'] || '').toLowerCase().includes(keyword) ||
        (item['经营类目三级'] || '').toLowerCase().includes(keyword)
      );
    },

    // 选择银联银行卡类目
    selectYlMcc(item) {
      this.tempYlMcc = item['MCC码'];
    },

    // 打开银联银行卡类目选择弹窗
    openYlMccPicker() {
      this.loadYlMccData();
      this.$refs.ylMccPopup.open('bottom');
    },

    // 关闭银联银行卡类目选择弹窗
    closeYlMccPicker() {
      this.$refs.ylMccPopup.close();
    },

    // 确认银联银行卡类目选择
    confirmYlMcc() {
      if (!this.tempYlMcc) {
        uni.showToast({
          title: '请选择银联银行卡类目',
          icon: 'none'
        });
        return;
      }

      const selectedItem = this.ylMccList.find(item => item['MCC码'] === this.tempYlMcc);
      if (selectedItem) {
        this.formData.ylMcc = selectedItem['MCC码'];
        this.ylMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
      }

      this.closeYlMccPicker();
      this.ylMccSearchKeyword = '';
      this.filteredYlMccList = this.ylMccList;
    },

    // ========== 注册区域选择器相关方法 ==========
    openRegRegionPicker() {
      this.$refs.regRegionPopup.open('bottom');
    },

    cancelRegRegion() {
      this.$refs.regRegionPopup.close();
      this.regRegionSearchKeyword = '';
      this.filteredRegRegionList = [];
    },

    searchRegRegion() {
      const keyword = this.regRegionSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredRegRegionList = [];
        return;
      }

      const results = [];
      for (const [provinceName, provinceData] of Object.entries(this.regionData || {})) {
        const provinceCode = provinceData.val;
        if (provinceName.toLowerCase().includes(keyword)) {
          results.push({
            fullPath: provinceName,
            province: provinceName,
            provinceCode: provinceCode,
            city: '',
            cityCode: '',
            district: '',
            districtCode: ''
          });
        }
        if (provinceData.items) {
          for (const [cityName, cityData] of Object.entries(provinceData.items)) {
            const cityCode = cityData.val;
            if (cityName.toLowerCase().includes(keyword)) {
              results.push({
                fullPath: `${provinceName} / ${cityName}`,
                province: provinceName,
                provinceCode: provinceCode,
                city: cityName,
                cityCode: cityCode,
                district: '',
                districtCode: ''
              });
            }
            if (cityData.items) {
              for (const [districtName, districtCode] of Object.entries(cityData.items)) {
                if (districtName.toLowerCase().includes(keyword)) {
                  results.push({
                    fullPath: `${provinceName} / ${cityName} / ${districtName}`,
                    province: provinceName,
                    provinceCode: provinceCode,
                    city: cityName,
                    cityCode: cityCode,
                    district: districtName,
                    districtCode: districtCode
                  });
                }
              }
            }
          }
        }
      }
      this.filteredRegRegionList = results;
    },

    selectRegRegionFromSearch(item) {
      this.tempRegRegion = {
        province: item.province,
        provinceCode: item.provinceCode,
        city: item.city,
        cityCode: item.cityCode,
        district: item.district,
        districtCode: item.districtCode
      };
      if (item.district) {
        this.confirmRegRegion();
      } else {
        this.regRegionSearchKeyword = '';
        this.filteredRegRegionList = [];
        if (item.province) {
          this.currentRegProvinceData = this.regionData[item.province];
          this.regRegionLevel = item.city ? 2 : 1;
        }
        if (item.city && this.currentRegProvinceData) {
          this.currentRegCityData = this.currentRegProvinceData.items[item.city];
        }
      }
    },

    selectRegProvince(name, data) {
      this.tempRegRegion.province = name;
      this.tempRegRegion.provinceCode = data.val;
      this.tempRegRegion.city = '';
      this.tempRegRegion.cityCode = '';
      this.tempRegRegion.district = '';
      this.tempRegRegion.districtCode = '';
      this.currentRegProvinceData = data;
      this.currentRegCityData = null;
      this.regRegionLevel = 1;
    },

    selectRegCity(name, data) {
      this.tempRegRegion.city = name;
      this.tempRegRegion.cityCode = data.val;
      this.tempRegRegion.district = '';
      this.tempRegRegion.districtCode = '';
      this.currentRegCityData = data;
      this.regRegionLevel = 2;
    },

    selectRegDistrict(name, code) {
      this.tempRegRegion.district = name;
      this.tempRegRegion.districtCode = code;
    },

    confirmRegRegion() {
      if (!this.tempRegRegion.province || !this.tempRegRegion.city || !this.tempRegRegion.district) {
        uni.showToast({ title: '请选择完整的省市区', icon: 'none' });
        return;
      }
      this.regRegionText = `${this.tempRegRegion.province} / ${this.tempRegRegion.city} / ${this.tempRegRegion.district}`;
      this.regRegion = [this.tempRegRegion.province, this.tempRegRegion.city, this.tempRegRegion.district];

      // 设置 formData 中的注册区域字段
      this.formData.regProvId = this.tempRegRegion.provinceCode;
      this.formData.regAreaId = this.tempRegRegion.cityCode;
      this.formData.regDistrictId = this.tempRegRegion.districtCode;

      this.$refs.regRegionPopup.close();
      this.regRegionSearchKeyword = '';
      this.filteredRegRegionList = [];
      this.regRegionLevel = 0;
    },

    // ========== 经营区域选择器相关方法 ==========
    openRegionPicker() {
      this.$refs.regionPopup.open('bottom');
    },

    cancelRegion() {
      this.$refs.regionPopup.close();
      this.regionSearchKeyword = '';
      this.filteredRegionList = [];
    },

    searchRegion() {
      const keyword = this.regionSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredRegionList = [];
        return;
      }

      const results = [];
      for (const [provinceName, provinceData] of Object.entries(this.regionData || {})) {
        const provinceCode = provinceData.val;
        if (provinceName.toLowerCase().includes(keyword)) {
          results.push({
            fullPath: provinceName,
            province: provinceName,
            provinceCode: provinceCode,
            city: '',
            cityCode: '',
            district: '',
            districtCode: ''
          });
        }
        if (provinceData.items) {
          for (const [cityName, cityData] of Object.entries(provinceData.items)) {
            const cityCode = cityData.val;
            if (cityName.toLowerCase().includes(keyword)) {
              results.push({
                fullPath: `${provinceName} / ${cityName}`,
                province: provinceName,
                provinceCode: provinceCode,
                city: cityName,
                cityCode: cityCode,
                district: '',
                districtCode: ''
              });
            }
            if (cityData.items) {
              for (const [districtName, districtCode] of Object.entries(cityData.items)) {
                if (districtName.toLowerCase().includes(keyword)) {
                  results.push({
                    fullPath: `${provinceName} / ${cityName} / ${districtName}`,
                    province: provinceName,
                    provinceCode: provinceCode,
                    city: cityName,
                    cityCode: cityCode,
                    district: districtName,
                    districtCode: districtCode
                  });
                }
              }
            }
          }
        }
      }
      this.filteredRegionList = results;
    },

    selectRegionFromSearch(item) {
      this.tempRegion = {
        province: item.province,
        provinceCode: item.provinceCode,
        city: item.city,
        cityCode: item.cityCode,
        district: item.district,
        districtCode: item.districtCode
      };
      if (item.district) {
        this.confirmRegion();
      } else {
        this.regionSearchKeyword = '';
        this.filteredRegionList = [];
        if (item.province) {
          this.currentProvinceData = this.regionData[item.province];
          this.regionLevel = item.city ? 2 : 1;
        }
        if (item.city && this.currentProvinceData) {
          this.currentCityData = this.currentProvinceData.items[item.city];
        }
      }
    },

    selectProvince(name, data) {
      this.tempRegion.province = name;
      this.tempRegion.provinceCode = data.val;
      this.tempRegion.city = '';
      this.tempRegion.cityCode = '';
      this.tempRegion.district = '';
      this.tempRegion.districtCode = '';
      this.currentProvinceData = data;
      this.currentCityData = null;
      this.regionLevel = 1;
    },

    selectCity(name, data) {
      this.tempRegion.city = name;
      this.tempRegion.cityCode = data.val;
      this.tempRegion.district = '';
      this.tempRegion.districtCode = '';
      this.currentCityData = data;
      this.regionLevel = 2;
    },

    selectDistrict(name, code) {
      this.tempRegion.district = name;
      this.tempRegion.districtCode = code;
    },

    confirmRegion() {
      if (!this.tempRegion.province || !this.tempRegion.city || !this.tempRegion.district) {
        uni.showToast({ title: '请选择完整的省市区', icon: 'none' });
        return;
      }
      this.regionText = `${this.tempRegion.province} / ${this.tempRegion.city} / ${this.tempRegion.district}`;
      this.region = [this.tempRegion.province, this.tempRegion.city, this.tempRegion.district];

      // 设置 formData 中的经营区域字段
      this.formData.provId = this.tempRegion.provinceCode;
      this.formData.areaId = this.tempRegion.cityCode;
      this.formData.districtId = this.tempRegion.districtCode;

      this.$refs.regionPopup.close();
      this.regionSearchKeyword = '';
      this.filteredRegionList = [];
      this.regionLevel = 0;
    },

    // ========== 银行所在区域选择器相关方法（二级：省市） ==========
    openBankRegionPicker() {
      this.$refs.bankRegionPopup.open('bottom');
    },

    cancelBankRegion() {
      this.$refs.bankRegionPopup.close();
      this.bankRegionSearchKeyword = '';
      this.filteredBankRegionList = [];
    },

    searchBankRegion() {
      const keyword = this.bankRegionSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredBankRegionList = [];
        return;
      }

      const results = [];
      for (const [provinceName, provinceData] of Object.entries(this.regionData || {})) {
        const provinceCode = provinceData.val;
        if (provinceName.toLowerCase().includes(keyword)) {
          results.push({
            fullPath: provinceName,
            province: provinceName,
            provinceCode: provinceCode,
            city: '',
            cityCode: ''
          });
        }
        if (provinceData.items) {
          for (const [cityName, cityData] of Object.entries(provinceData.items)) {
            const cityCode = cityData.val;
            if (cityName.toLowerCase().includes(keyword)) {
              results.push({
                fullPath: `${provinceName} / ${cityName}`,
                province: provinceName,
                provinceCode: provinceCode,
                city: cityName,
                cityCode: cityCode
              });
            }
          }
        }
      }
      this.filteredBankRegionList = results;
    },

    selectBankRegionFromSearch(item) {
      this.tempBankRegion = {
        province: item.province,
        provinceCode: item.provinceCode,
        city: item.city,
        cityCode: item.cityCode
      };
      if (item.city) {
        this.confirmBankRegion();
      } else {
        this.bankRegionSearchKeyword = '';
        this.filteredBankRegionList = [];
        if (item.province) {
          this.currentBankProvinceData = this.regionData[item.province];
          this.bankRegionLevel = 1;
        }
      }
    },

    selectBankProvince(name, data) {
      this.tempBankRegion.province = name;
      this.tempBankRegion.provinceCode = data.val;
      this.tempBankRegion.city = '';
      this.tempBankRegion.cityCode = '';
      this.currentBankProvinceData = data;
      this.bankRegionLevel = 1;
    },

    selectBankCity(name, data) {
      this.tempBankRegion.city = name;
      this.tempBankRegion.cityCode = data.val;
    },

    confirmBankRegion() {
      if (!this.tempBankRegion.province || !this.tempBankRegion.city) {
        uni.showToast({ title: '请选择完整的省市', icon: 'none' });
        return;
      }
      this.bankRegionText = `${this.tempBankRegion.province} / ${this.tempBankRegion.city}`;
      this.formData.cardInfo.provId = this.tempBankRegion.provinceCode;
      this.formData.cardInfo.areaId = this.tempBankRegion.cityCode;
      this.$refs.bankRegionPopup.close();
      this.bankRegionSearchKeyword = '';
      this.filteredBankRegionList = [];
      this.bankRegionLevel = 0;
    },

    // 上传开户许可证
    async uploadRegAcctPic() {
      await this.chooseImage("regAcctPic");
    },

    // 上传持卡人身份证人像面
    async uploadSettleCertFrontPic() {
      await this.chooseImage("settleCertFrontPic");
      if (this.settleCertFrontPic) {
        await this.recognizeIdCard(this.settleCertFrontPic, 'front', "settleCertFrontPic");
      }
    },

    // 上传持卡人身份证国徽面
    async uploadSettleCertBackPic() {
      await this.chooseImage("settleCertBackPic");
      if (this.settleCertBackPic) {
        await this.recognizeIdCard(this.settleCertBackPic, 'back', "settleCertBackPic");
      }
    },

    // 上传授权委托书（支持图片和文档）
    async uploadAuthEntrustPic() {
      // #ifdef MP-WEIXIN
      // 小程序：使用 chooseMessageFile 支持图片和文档
      uni.chooseMessageFile({
        count: 1,
        type: 'all',
        extension: ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'pdf', 'doc', 'docx'],
        success: async (res) => {
          if (res.tempFiles && res.tempFiles.length > 0) {
            const file = res.tempFiles[0];
            const filePath = file.path;
            const fileName = file.name || '';
            const fileExt = fileName.split('.').pop().toLowerCase();
            const isDoc = ['pdf', 'doc', 'docx'].includes(fileExt);

            try {
              uni.showLoading({title: '上传中...'});

              const uploadResult = await this.uploadFile(filePath, "temp");
              console.log('授权委托书上传结果:', uploadResult);

              this.authEntrustPic = imageUtil.getImageUrl(uploadResult.url);
              this.authEntrustPicIsDoc = isDoc;
              this.authEntrustPicFileName = fileName;
            } catch (uploadError) {
              console.error("授权委托书上传失败:", uploadError);
              uni.showToast({
                title: uploadError.message || '上传失败',
                icon: 'none',
                duration: 2000
              });
            } finally {
              uni.hideLoading();
            }
          }
        },
        fail: (err) => {
          console.log('选择文件取消或失败:', err);
        }
      });
      // #endif

      // #ifdef H5
      // H5：只支持图片上传
      await this.chooseImage("authEntrustPic");
      if (this.authEntrustPic) {
        try {
          uni.showLoading({title: '上传中...'});

          const uploadResult = await this.uploadFile(this.authEntrustPic, "temp");
          console.log('授权委托书上传结果:', uploadResult);

          this.authEntrustPic = imageUtil.getImageUrl(uploadResult.url);
          this.authEntrustPicIsDoc = false;
          this.authEntrustPicFileName = "";
        } catch (uploadError) {
          console.error("授权委托书图片上传失败:", uploadError);
          uni.showToast({
            title: uploadError.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
        } finally {
          uni.hideLoading();
        }
      }
      // #endif
    },

    // 下载授权委托书模板
    downloadAuthEntrustTemplate() {
      // ⚠️ 阻塞项：该模板文件实测已不存在——https://qaw.wwyxc.xyz/.../jssqs.docx 返回 404，
      // 生产域名同名路径同样 404，且整台服务器上 find /www -iname "jssqs*" 无任何结果
      // （证据见 F:\AI\DP\_fix_report_shop_domain.md）。
      // 未编造替代 URL：需甲方提供 jssqs.docx，放进 uploads/images/public/ 后本按钮即可恢复。
      const templateUrl = `${STATIC_DATA_BASE}/jssqs.docx`;

      // #ifdef MP-WEIXIN
      uni.showLoading({ title: '下载中...' });
      uni.downloadFile({
        url: templateUrl,
        success: (res) => {
          if (res.statusCode === 200) {
            console.log('下载成功，临时路径:', res.tempFilePath);
            // 保存到本地
            uni.saveFile({
              tempFilePath: res.tempFilePath,
              success: (saveRes) => {
                uni.hideLoading();
                console.log('保存成功，本地路径:', saveRes.savedFilePath);
                uni.showToast({
                  title: '下载成功，正在打开...',
                  icon: 'none',
                  duration: 800
                });
                // 打开文档，显示右上角菜单可以转发或用其他应用打开
                setTimeout(() => {
                  wx.openDocument({
                    showMenu: true,
                    fileType: 'docx',
                    filePath: saveRes.savedFilePath,
                    success: () => {
                      console.log('打开文档成功');
                    },
                    fail: (err) => {
                      console.error('打开文档失败:', err);
                      uni.showToast({
                        title: '文件已保存，请到文件管理器查看',
                        icon: 'none',
                        duration: 2000
                      });
                    }
                  });
                }, 800);
              },
              fail: (err) => {
                uni.hideLoading();
                console.error('保存文件失败:', err);
                uni.showToast({
                  title: '保存失败',
                  icon: 'none'
                });
              }
            });
          } else {
            uni.hideLoading();
            // 实测该模板文件不存在（服务端 404），不再是"稍后重试"就能成功的问题
            uni.showToast({
              title: '模板文件暂不可用，请联系客服',
              icon: 'none',
              duration: 2500
            });
          }
        },
        fail: (err) => {
          uni.hideLoading();
          console.error('下载文件失败:', err);
          uni.showToast({
            title: '模板文件暂不可用，请联系客服',
            icon: 'none',
            duration: 2500
          });
        }
      });
      // #endif

      // #ifdef H5
      // H5直接打开链接下载
      window.open(templateUrl, '_blank');
      // #endif
    },

    bindCardRegionChange(e) {
      console.log('picker发送选择改变，携带值为', e.detail.code);
      this.cardRegion = e.detail.value;
      const codes = e.detail.code;
      // 更新formData中的地址信息
      if (codes && codes.length >= 3) {
        // 设置省份信息
        this.formData.cardInfo.provId = codes[0];

        // 设置城市信息
        this.formData.cardInfo.areaId = codes[1];

        // 设置区信息
        // this.formData.districtId = codes[2];
      }
    },
    bindRegRegionChange(e) {
      console.log('picker发送选择改变，携带值为', e.detail.code);
      this.regRegion = e.detail.value;
      const codes = e.detail.code;
      // 更新formData中的地址信息
      if (codes && codes.length >= 3) {
        // 设置省份信息
        this.formData.regProvId = codes[0];

        // 设置城市信息
        this.formData.regAreaId = codes[1];

        // 设置区信息
        this.formData.regDistrictId = codes[2];
      }
    },
    // 地址选择器改变事件
    bindRegionChange(e) {
      console.log('picker发送选择改变，携带值为', e.detail.code);
      this.region = e.detail.value;
      const codes = e.detail.code;
      // 更新formData中的地址信息
      if (codes && codes.length >= 3) {
        // 设置省份信息
        this.formData.provId = codes[0];

        // 设置城市信息
        this.formData.areaId = codes[1];

        // 设置区信息
        this.formData.districtId = codes[2];
      }
    },

    // 打开类型选择弹出层
    openTypeSelector() {
      this.isPopupOpen = true;
    },

    // 关闭类型选择弹出层
    closeTypeSelector() {
      this.isPopupOpen = false;
    },

    // 选择类型
    selectType(value) {
      this.selectedType = value;
      this.getMerchant();
      this.isPopupOpen = false;
      // 重置表单数据
      this.resetFormData();
      // 个体工商户自动设置 ent_type = "5"
      if (value === 'individual') {
        this.formData.entType = "5";
        this.entTypeIndex = 4; // "个体工商户"在选项中的索引
      }
    },

    // 重置表单数据
    resetFormData() {
      this.formData = {
        // 基本信息
        regName: "",
        shortName: "",
        receiptName: "",
        merEnName: "",
        entType: "",
        busiType: "",
        mcc: "",
        sceneType: "",
        licenseCode: "",
        licenseType: "NATIONAL_LEGAL_MERGE",
        licenseValidityType: "1",  // 默认长期有效
        licenseBeginDate: "",
        licenseEndDate: "",
        foundDate: "",
        regCapital: "",
        businessScope: "",
        regDetail: "",
        detailAddr: "",

        // 地区信息
        provId: "",
        areaId: "",
        districtId: "",
        regProvId: "",
        regAreaId: "",
        regDistrictId: "",

        // 法人信息
        legalName: "",
        legalCertType: "00",
        legalCertNo: "",
        legalCertValidityType: "0",
        legalCertBeginDate: "",
        legalCertEndDate: "",
        legalAddr: "",
        legalMobileNo: "",

        // 联系信息
        contactName: "",
        contactMobileNo: "",
        contactEmail: "",
        loginName: "",
        servicePhone: "",
        smsSendFlag: "",

        // 银行卡信息
        cardInfo: {
          cardType: "",
          cardName: "",
          cardNo: "",
          provId: "",
          areaId: "",
          branchCode: "",
          branchName: "",
          bankCode: "",
          bankName: "",
          certType: "00",
          certNo: "",
          certValidityType: "",
          certBeginDate: "",
          certEndDate: "",
          mp: ""
        },
        openLicenceNo: ""
      };
      // 重置图片
      this.licensePic = "";
      this.legalCertFrontPic = "";
      this.legalCertBackPic = "";
      this.idCardFrontPic = "";
      this.idCardBackPic = "";
      this.bankCardPic = "";
      this.storePhotos.forEach(photo => {
        photo.url = "";
      });
      // 重置选择器索引
      this.entTypeIndex = -1;
      this.busiTypeIndex = -1;
      this.licenseTypeIndex = 0;
      this.smsSendFlagIndex = -1;
      this.mccIndex = 0;
      this.sceneTypeIndex = -1;
      this.licenseValidityIndex = 1;  // 默认长期有效
      this.legalCertTypeIndex = 0;
      this.legalCertValidityIndex = 0;
      this.cardTypeIndex = 0;  // 默认对公账户
      this.certTypeIndex = 0;
      this.certValidityTypeIndex = -1;
    },

    // 选择器事件处理
    onEntTypeChange(e) {
      this.entTypeIndex = e.detail.value;
      this.formData.entType = this.entTypeValues[e.detail.value];
    },

    onLicenseValidityChange(e) {
      this.licenseValidityIndex = e.detail.value;
      this.formData.licenseValidityType = this.licenseValidityValues[e.detail.value];
    },

    onMccChange(e) {
      this.mccIndex = e.detail.value;
      this.formData.mcc = this.mccValues[e.detail.value];
    },

    onSceneTypeChange(e) {
      this.sceneTypeIndex = e.detail.value;
      this.formData.sceneType = this.sceneTypeValues[e.detail.value];
    },

    onLegalCertTypeChange(e) {
      this.legalCertTypeIndex = e.detail.value;
      this.formData.legalCertType = this.legalCertTypeValues[e.detail.value];
      this.touchedLegalCertType = true;
      this.syncDerivedFields(true);
    },

    onLegalCertValidityChange(e) {
      this.legalCertValidityIndex = e.detail.value;
      this.formData.legalCertValidityType = this.legalCertValidityValues[e.detail.value];
      this.touchedLegalCertValidityType = true;
      this.syncDerivedFields(true);
    },

    onCardTypeChange(e) {
      const newCardType = this.cardTypeValues[e.detail.value];
      const oldCardType = this.formData.cardInfo.cardType;

      // 如果类型没有改变，直接返回
      if (oldCardType === newCardType) {
        return;
      }

      // 清空银行卡模块信息的方法
      const clearCardInfo = () => {
        this.cardTypeIndex = e.detail.value;
        this.formData.cardInfo = {
          cardType: newCardType,
          cardName: "",
          cardNo: "",
          provId: "",
          areaId: "",
          branchCode: "",
          branchName: "",
          bankCode: "",
          bankName: "",
          certType: "00",
          certNo: "",
          certValidityType: "",
          certBeginDate: "",
          certEndDate: "",
          mp: ""
        };
        // 清空银行卡相关图片
        this.bankCardPic = "";
        this.settleCertFrontPic = "";
        this.settleCertBackPic = "";
        this.regAcctPic = "";
        this.authEntrustPic = "";
        this.authEntrustPicIsDoc = false;
        this.authEntrustPicFileName = "";
        // 清空开户地显示文本
        this.bankRegionText = "";
        // 重置持卡人证件相关索引
        this.certTypeIndex = 0;
        this.certValidityTypeIndex = -1;
        // 重置银行卡相关手动修改标记
        this.touchedBankCardPic = false;
        this.touchedRegAcctPic = false;
        this.touchedSettleCertFrontPic = false;
        this.touchedSettleCertBackPic = false;
        this.touchedCardName = false;
        this.touchedCardCertType = false;
        this.touchedCardCertNo = false;
        this.touchedCardCertValidityType = false;
        this.touchedCardCertBeginDate = false;
        this.touchedCardCertEndDate = false;
      };

      // 检查是否有已填写的信息
      const ci = this.formData.cardInfo;
      const hasFilledInfo = ci.cardName || ci.cardNo || ci.provId || ci.areaId ||
                           ci.branchCode || ci.certNo || ci.certBeginDate || ci.certEndDate || ci.mp ||
                           this.settleCertFrontPic || this.settleCertBackPic ||
                           this.regAcctPic || this.authEntrustPic;

      // 编辑模式且有已填写信息时，弹窗确认
      if (this.isEdit && hasFilledInfo) {
        uni.showModal({
          title: "提示",
          content: "切换账户类型将清空已填写的银行卡信息，是否继续？",
          success: (res) => {
            if (res.confirm) {
              clearCardInfo();
              this.touchedCardType = true;
              this.syncDerivedFields(true);
            }
            // 用户取消，不做任何操作（保持原状）
          }
        });
      } else {
        // 新增模式或没有已填写信息，直接切换并清空
        clearCardInfo();
        this.touchedCardType = true;
        this.syncDerivedFields(true);
      }
    },

    onCertTypeChange(e) {
      this.certTypeIndex = e.detail.value;
      this.formData.cardInfo.certType = this.certTypeValues[e.detail.value];
      this.touchedCardCertType = true;
    },

    onCertValidityTypeChange(e) {
      this.certValidityTypeIndex = e.detail.value;
      this.formData.cardInfo.certValidityType = this.certValidityTypeValues[e.detail.value];
      this.touchedCardCertValidityType = true;
      // 如果选择长期有效，清空截止日期
      if (this.formData.cardInfo.certValidityType === '1') {
        this.formData.cardInfo.certEndDate = '';
      }
    },

    onCertBeginDateChange(e) {
      this.formData.cardInfo.certBeginDate = e.detail.value;
      this.touchedCardCertBeginDate = true;
    },

    // 证照类型选择器
    onLicenseTypeChange(e) {
      this.licenseTypeIndex = e.detail.value;
      this.formData.licenseType = this.licenseTypeValues[e.detail.value];
    },

    // 商户通知方式选择器
    onSmsSendFlagChange(e) {
      this.smsSendFlagIndex = e.detail.value;
      this.formData.smsSendFlag = this.smsSendFlagValues[e.detail.value];
    },

    // 日期选择器事件处理（证照/营业执照日期）
    onLicenseBeginDateChange(e) {
      this.formData.licenseBeginDate = e.detail.value;
    },

    onLicenseEndDateChange(e) {
      this.formData.licenseEndDate = e.detail.value;
    },

    onFoundDateChange(e) {
      this.formData.foundDate = e.detail.value;
    },

    onLegalCertBeginDateChange(e) {
      this.formData.legalCertBeginDate = e.detail.value;
      this.touchedLegalCertBeginDate = true;
      this.syncDerivedFields(true);
    },

    onLegalCertEndDateChange(e) {
      this.formData.legalCertEndDate = e.detail.value;
      this.touchedLegalCertEndDate = true;
      this.syncDerivedFields(true);
    },

    onCertEndDateChange(e) {
      this.formData.cardInfo.certEndDate = e.detail.value;
      this.touchedCardCertEndDate = true;
    },

    // 地址选择事件处理
    onProvinceChange(e) {
      this.provIndex = e.detail.value;
      const provinceName = this.provinceList[this.provIndex];
      const provinceCode = this.provinceCodeMap[provinceName];
      this.formData.provId = provinceCode;

      // 重置市
      this.cityIndex = 0;
      this.formData.areaId = '';

      // 更新城市列表
      this.updateCityList(provinceCode);
    },

    onCityChange(e) {
      this.cityIndex = e.detail.value;
      const cityName = this.cityList[this.cityIndex];
      const cityCode = this.cityCodeMap[cityName];
      this.formData.areaId = cityCode;
    },

    // 更新地址列表方法
    updateCityList(provinceCode) {
      const province = this.provinceData.find(p => p.code === provinceCode);
      if (province && province.cities) {
        this.cityList = province.cities.map(city => city.name);
        this.cityCodeMap = {};
        province.cities.forEach(city => {
          this.cityCodeMap[city.name] = city.code;
        });
      } else {
        this.cityList = [];
        this.cityCodeMap = {};
      }
    },

    // 初始化地址数据
    initAddressData() {
      const provinceData = require('@/utils/provinces.js').default;
      this.provinceData = provinceData;
      this.provinceList = provinceData.map(province => province.name);
      this.provinceCodeMap = {};
      provinceData.forEach(province => {
        this.provinceCodeMap[province.name] = province.code;
      });
    },

    // 图片上传相关方法
    async uploadBusinessLicense() {
      await this.chooseImage("license");
      if (this.licensePic) {
        await this.recognizeBusinessLicense(this.licensePic);
      }
    },

    async uploadLegalCertFront() {
      await this.chooseImage("legalCertFront");
      if (this.legalCertFrontPic) {
        await this.recognizeIdCard(this.legalCertFrontPic, 'front', "legalCertFront");
      }
    },

    async uploadLegalCertBack() {
      await this.chooseImage("legalCertBack");
      if (this.legalCertBackPic) {
        await this.recognizeIdCard(this.legalCertBackPic, 'back', "legalCertBack");
      }
    },

    async uploadIdCardFront() {
      await this.chooseImage("idCardFront");
      if (this.idCardFrontPic) {
        await this.recognizeIdCard(this.idCardFrontPic, 'front', "idCardFront");
      }
    },

    async uploadIdCardBack() {
      await this.chooseImage("idCardBack");
      if (this.idCardBackPic) {
        await this.recognizeIdCard(this.idCardBackPic, 'back', "idCardBack");
      }
    },

    async uploadBankCard() {
      await this.chooseImage("bankCard");
      if (this.bankCardPic) {
        await this.recognizeBankCard(this.bankCardPic, 'band', 'cc');
      }
    },

    // 删除图片
    deleteImage(type) {
      switch (type) {
        case 'license':
          this.licensePic = "";
          break;
        case 'legalCertFront':
          this.legalCertFrontPic = "";
          break;
        case 'legalCertBack':
          this.legalCertBackPic = "";
          break;
        case 'idCardFront':
          this.idCardFrontPic = "";
          break;
        case 'idCardBack':
          this.idCardBackPic = "";
          break;
        case 'bankCard':
          this.bankCardPic = "";
          this.touchedBankCardPic = false;
          break;
        case 'regAcctPic':
          this.regAcctPic = "";
          this.touchedRegAcctPic = false;
          this.syncDerivedFields();
          break;
        case 'settleCertFrontPic':
          this.settleCertFrontPic = "";
          this.touchedSettleCertFrontPic = false;
          break;
        case 'settleCertBackPic':
          this.settleCertBackPic = "";
          this.touchedSettleCertBackPic = false;
          break;
        case 'authEntrustPic':
          this.authEntrustPic = "";
          this.authEntrustPicIsDoc = false;
          this.authEntrustPicFileName = "";
          break;
      }
    },
    initNavBar() {
      const systemInfo = uni.getSystemInfoSync();
      this.statusBarHeight = systemInfo.statusBarHeight || 0;
    },
    checkIPhoneX() {
      const systemInfo = uni.getSystemInfoSync();
      this.isIPhoneX = /iphone x|iphone 11|iphone 12|iphone 13/i.test(
          systemInfo.model.toLowerCase()
      );
    },
    initFormData() {
      // 初始化表单数据
    },
    formatWithRegex(dateStr) {
      // 匹配年、月、日并捕获数字
      return dateStr.replace(
          /^(\d+)年(\d+)月(\d+)日$/,
          // 替换函数：对月和日补零后拼接
          (match, year, month, day) => {
            return `${year}${String(month).padStart(2, '0')}${String(day).padStart(2, '0')}`;
          }
      );
    },
    // OCR识别方法
    async recognizeBusinessLicense(imagePath) {
      try {
        uni.showLoading({title: '上传中...'});

        // 1. 先上传图片到文件服务器保存
        let uploadResult;
        try {
          uploadResult = await this.uploadFile(imagePath, "temp");
          console.log('营业执照上传结果:', uploadResult);
        } catch (uploadError) {
          console.error("营业执照图片上传失败:", uploadError);
          uni.showToast({
            title: uploadError.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 2. 更新图片预览
        const picUrl = imageUtil.getImageUrl(uploadResult.url);
        this.licensePic = picUrl;
        // 显示营业执照其他字段
        this.showLicenseFields = true;

        // 3. 检查文件大小，超过2M跳过OCR
        if (this.lastChosenFileSize > 2 * 1024 * 1024) {
          uni.showToast({
            title: '图片超过2M，无法使用OCR识别',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 4. 调用OCR识别
        uni.showLoading({title: '识别中...'});
        const ocrResult = await this.callBizLicenseOcr(imagePath);
        console.log('营业执照OCR识别结果:', ocrResult);

        // 5. 将OCR识别结果赋值到表单字段
        if (ocrResult) {
          if (ocrResult.companyName) this.formData.regName = ocrResult.companyName;
          if (ocrResult.socialCreditCode) this.formData.licenseCode = ocrResult.socialCreditCode;
          if (ocrResult.establishmentDate) this.formData.foundDate = ocrResult.establishmentDate;
          if (ocrResult.registeredCapital) {
            this.formData.regCapital = this.convertChineseCapitalToNumber(ocrResult.registeredCapital);
          }
          if (ocrResult.address) {
            this.formData.regDetail = ocrResult.address;
            this.formData.detailAddr = ocrResult.address;
          }
          if (ocrResult.businessScope) this.formData.businessScope = ocrResult.businessScope;
          // 证照有效期开始日期：优先用validityStartDate，没有则用成立日期establishmentDate
          if (ocrResult.validityStartDate) {
            this.formData.licenseBeginDate = ocrResult.validityStartDate;
          } else if (ocrResult.establishmentDate) {
            this.formData.licenseBeginDate = ocrResult.establishmentDate;
          }
          // 截止日期：只有是有效日期格式才赋值，并改为非长期有效
          if (ocrResult.validityEndDate && this.isValidDateFormat(ocrResult.validityEndDate)) {
            this.formData.licenseEndDate = ocrResult.validityEndDate;
            this.formData.licenseValidityType = '0';  // 非长期有效
            this.licenseValidityIndex = 0;
          }
          // 如果没有识别到有效截止日期，保持默认的长期有效（不做任何修改）
          // 法定代表人
          if (ocrResult.legalRepresentative) this.formData.legalName = ocrResult.legalRepresentative;
          // 公司类型 - 精确匹配，匹配不上则不设置
          if (ocrResult.type) {
            const entTypeResult = this.mapOcrTypeToEntType(ocrResult.type);
            if (entTypeResult) {
              this.formData.entType = entTypeResult.value;
              this.entTypeIndex = entTypeResult.index;
            }
          }
          this.syncDerivedFields(true);
        }
      } catch (error) {
        console.error('营业执照OCR识别失败:', error);
        uni.showToast({title: 'OCR识别失败，请手动填写', icon: 'none'});
      } finally {
        uni.hideLoading();
      }
    },

    // OCR公司类型映射到表单entType值
    // 精确匹配规则，匹配不上返回null，不设置任何值
    mapOcrTypeToEntType(ocrType) {
      if (!ocrType) return null;

      // entTypeOptions: ["政府机构", "国营企业", "私营企业", "外资企业", "个体工商户", "其它组织", "事业单位", "业主委员会"]
      // entTypeValues:  ["1",       "2",       "3",       "4",       "5",         "6",       "7",       "9"]

      // 按优先级匹配
      // 1. 个体工商户 - 包含"个体"
      if (ocrType.includes('个体')) {
        return { value: '5', index: 4 };
      }
      // 2. 外资企业 - 包含"外商"或"外资"或"台港澳"或"外国"
      if (ocrType.includes('外商') || ocrType.includes('外资') || ocrType.includes('台港澳') || ocrType.includes('外国')) {
        return { value: '4', index: 3 };
      }
      // 3. 国营企业 - 包含"国有独资"
      if (ocrType.includes('国有独资')) {
        return { value: '2', index: 1 };
      }
      // 4. 私营企业 - 包含"有限责任公司"或"股份有限公司"
      if (ocrType.includes('有限责任公司') || ocrType.includes('股份有限公司')) {
        return { value: '3', index: 2 };
      }
      // 5. 事业单位 - 包含"事业单位"
      if (ocrType.includes('事业单位')) {
        return { value: '7', index: 6 };
      }
      // 6. 政府机构 - 包含"机关"或"政府"
      if (ocrType.includes('机关') || ocrType.includes('政府')) {
        return { value: '1', index: 0 };
      }
      // 7. 其它组织 - 包含"合伙企业"或"社会团体"或"民办非企业"或"基金会"
      if (ocrType.includes('合伙企业') || ocrType.includes('社会团体') || ocrType.includes('民办非企业') || ocrType.includes('基金会')) {
        return { value: '6', index: 5 };
      }

      // 匹配不上，返回null，不设置任何值
      return null;
    },

    // 中文大写金额转换为数字
    // 示例：叁佰万元整 → 3000000，伍佰万元整 → 5000000，壹万元整 → 10000
    convertChineseCapitalToNumber(str) {
      if (!str) return '';

      // 如果已经是纯数字，直接返回
      if (/^[\d]+(\.[\d]+)?$/.test(str)) {
        return str;
      }

      // 中文大写数字映射
      const chineseNumMap = {
        '零': 0, '壹': 1, '贰': 2, '叁': 3, '肆': 4,
        '伍': 5, '陆': 6, '柒': 7, '捌': 8, '玖': 9,
        '〇': 0, '一': 1, '二': 2, '三': 3, '四': 4,
        '五': 5, '六': 6, '七': 7, '八': 8, '九': 9
      };

      // 单位映射
      const unitMap = {
        '拾': 10, '十': 10,
        '佰': 100, '百': 100,
        '仟': 1000, '千': 1000,
        '万': 10000, '萬': 10000,
        '亿': 100000000, '億': 100000000
      };

      try {
        // 移除"元"、"整"、"圆"等后缀
        let cleanStr = str.replace(/[元圆整]+/g, '');

        let result = 0;
        let temp = 0;      // 当前段的值
        let section = 0;   // 当前节的值（万以下、亿以下）

        for (let i = 0; i < cleanStr.length; i++) {
          const char = cleanStr[i];

          if (chineseNumMap[char] !== undefined) {
            temp = chineseNumMap[char];
          } else if (unitMap[char] !== undefined) {
            const unit = unitMap[char];

            if (unit === 10000) {
              // 遇到"万"，把之前累积的值乘以万
              section = (section + temp) * unit;
              temp = 0;
            } else if (unit === 100000000) {
              // 遇到"亿"，把之前累积的值乘以亿
              result = (result + section + temp) * unit;
              section = 0;
              temp = 0;
            } else {
              // 拾、佰、仟
              if (temp === 0) temp = 1; // 处理"拾"前面没有数字的情况
              section += temp * unit;
              temp = 0;
            }
          }
        }

        // 加上最后剩余的值
        result += section + temp;

        // 返回原始数值
        if (result > 0) {
          return String(result);
        }

        // 转换失败，返回原字符串去除非数字字符
        return str.replace(/[^\d.]/g, '');
      } catch (e) {
        console.error('注册资本转换失败:', e);
        // 转换失败，返回原字符串去除非数字字符
        return str.replace(/[^\d.]/g, '');
      }
    },

    // 压缩图片用于OCR识别（已弃用，改为直接上传原图并限制2M大小）
    // compressImageForOcr(imagePath) {
    //   return new Promise((resolve, reject) => {
    //     // #ifdef H5
    //     // H5端使用Canvas压缩图片
    //     const img = new Image();
    //     img.crossOrigin = 'Anonymous';
    //     img.onload = () => {
    //       const canvas = document.createElement('canvas');
    //       const ctx = canvas.getContext('2d');
    //
    //       // 计算压缩后的尺寸，最大宽高1200px
    //       let width = img.width;
    //       let height = img.height;
    //       const maxSize = 1200;
    //
    //       if (width > maxSize || height > maxSize) {
    //         if (width > height) {
    //           height = Math.round(height * maxSize / width);
    //           width = maxSize;
    //         } else {
    //           width = Math.round(width * maxSize / height);
    //           height = maxSize;
    //         }
    //       }
    //
    //       canvas.width = width;
    //       canvas.height = height;
    //       ctx.drawImage(img, 0, 0, width, height);
    //
    //       // 转换为blob
    //       canvas.toBlob((blob) => {
    //         if (blob) {
    //           const compressedUrl = URL.createObjectURL(blob);
    //           console.log('H5图片压缩成功');
    //           resolve(compressedUrl);
    //         } else {
    //           console.error('H5图片压缩失败，使用原图');
    //           resolve(imagePath);
    //         }
    //       }, 'image/jpeg', 0.6);
    //     };
    //     img.onerror = () => {
    //       console.error('H5加载图片失败，使用原图');
    //       resolve(imagePath);
    //     };
    //     img.src = imagePath;
    //     // #endif
    //
    //     // #ifndef H5
    //     // 小程序/App端使用uni.compressImage
    //     uni.compressImage({
    //       src: imagePath,
    //       quality: 60,
    //       success: (res) => {
    //         console.log('图片压缩成功:', res.tempFilePath);
    //         resolve(res.tempFilePath);
    //       },
    //       fail: (error) => {
    //         console.error('图片压缩失败，使用原图:', error);
    //         resolve(imagePath);
    //       }
    //     });
    //     // #endif
    //   });
    // },

    // 调用后端微信OCR接口识别营业执照
    async callBizLicenseOcr(imagePath) {
      return new Promise((resolve, reject) => {
        uni.uploadFile({
          url: baseURL + '/ai/wx/yingyeimage',
          filePath: imagePath,
          name: 'image',
          header: {
            'Authorization': uni.getStorageSync('token') ? `Bearer ${uni.getStorageSync('token')}` : ''
          },
          success: (res) => {
            console.log('营业执照OCR响应:', res);
            try {
              const response = JSON.parse(res.data);
              if (res.statusCode === 200 && response && response.success === true && response.data) {
                resolve(response.data);
              } else {
                // 检查是否是大小超限错误
                if (response && response.message && response.message.includes('size')) {
                  uni.showToast({
                    title: '图片不能超过2M，请重新选择',
                    icon: 'none',
                    duration: 2000
                  });
                }
                console.error('营业执照OCR失败:', response);
                resolve(null);
              }
            } catch (error) {
              console.error('解析OCR响应失败:', error);
              resolve(null);
            }
          },
          fail: (error) => {
            console.error('营业执照OCR请求失败:', error);
            resolve(null);
          }
        });
      });
    },

    // 调用后端微信OCR接口识别身份证
    async callIdCardOcr(imagePath, isFront) {
      return new Promise((resolve, reject) => {
        uni.uploadFile({
          url: baseURL + '/ai/wx/idcard',
          filePath: imagePath,
          name: 'image',
          header: {
            'Authorization': uni.getStorageSync('token') ? `Bearer ${uni.getStorageSync('token')}` : ''
          },
          formData: {
            isFront: isFront ? 'true' : 'false'
          },
          success: (res) => {
            console.log('身份证OCR响应:', res);
            try {
              const response = JSON.parse(res.data);
              if (res.statusCode === 200 && response && response.success === true && response.data) {
                resolve(response.data);
              } else {
                // 检查是否是大小超限错误
                if (response && response.message && response.message.includes('size')) {
                  uni.showToast({
                    title: '图片不能超过2M，请重新选择',
                    icon: 'none',
                    duration: 2000
                  });
                }
                console.error('身份证OCR失败:', response);
                resolve(null);
              }
            } catch (error) {
              console.error('解析OCR响应失败:', error);
              resolve(null);
            }
          },
          fail: (error) => {
            console.error('身份证OCR请求失败:', error);
            resolve(null);
          }
        });
      });
    },

    // 调用后端微信OCR接口识别银行卡
    async callBankCardOcr(imagePath) {
      return new Promise((resolve, reject) => {
        uni.uploadFile({
          url: baseURL + '/ai/wx/bankcard',
          filePath: imagePath,
          name: 'image',
          header: {
            'Authorization': uni.getStorageSync('token') ? `Bearer ${uni.getStorageSync('token')}` : ''
          },
          success: (res) => {
            console.log('银行卡OCR响应:', res);
            try {
              const response = JSON.parse(res.data);
              if (res.statusCode === 200 && response && response.success === true && response.data) {
                resolve(response.data);
              } else {
                // 检查是否是大小超限错误
                if (response && response.message && response.message.includes('size')) {
                  uni.showToast({
                    title: '图片不能超过2M，请重新选择',
                    icon: 'none',
                    duration: 2000
                  });
                }
                console.error('银行卡OCR失败:', response);
                resolve(null);
              }
            } catch (error) {
              console.error('解析OCR响应失败:', error);
              resolve(null);
            }
          },
          fail: (error) => {
            console.error('银行卡OCR请求失败:', error);
            resolve(null);
          }
        });
      });
    },

    // 微信服务市场OCR方法（已废弃，改用后端API）
    // ocrExecute(imagePath, dateType, ocrType, callback) {
    //   console.log('ocrExecute', imagePath, dateType, ocrType)
    //   wx.serviceMarket.invokeService({
    //     service: 'wx79ac3de8be320b71', // '固定为服务商OCR的appid，非小程序appid',
    //     api: 'OcrAllInOne',
    //     data: {
    //       img_url: imagePath,
    //       data_type: dateType,
    //       ocr_type: ocrType,
    //     },
    //   }).then(res => {
    //     console.log('invokeService success', res)
    //     if (res.errMsg === 'invokeService:ok') {
    //       if (callback) callback(res.data);
    //     }
    //   }).catch(err => {
    //     console.error('invokeService fail', err)
    //     wx.showModal({
    //       title: 'fail',
    //       content: err + '',
    //     })
    //   })
    // },

    async recognizeIdCard(imagePath, type, field) {
      try {
        uni.showLoading({title: '上传中...'});

        // 1. 判断是正面还是反面
        const isFront = (type === 'front');

        // 2. 先上传图片到文件服务器保存
        let uploadResult;
        try {
          uploadResult = await this.uploadFile(imagePath, "temp");
          console.log('身份证上传结果:', uploadResult);
        } catch (uploadError) {
          console.error("身份证图片上传失败:", uploadError);
          uni.showToast({
            title: uploadError.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        const picUrl = imageUtil.getImageUrl(uploadResult.url);

        // 3. 先设置图片预览
        switch (field) {
          case "license":
            this.licensePic = picUrl;
            break;
          case "legalCertFront":
            this.legalCertFrontPic = picUrl;
            break;
          case "legalCertBack":
            this.legalCertBackPic = picUrl;
            break;
          case "idCardFront":
            this.idCardFrontPic = picUrl;
            break;
          case "idCardBack":
            this.idCardBackPic = picUrl;
            break;
          case "bankCard":
            this.bankCardPic = picUrl;
            break;
          case "settleCertFrontPic":
            this.settleCertFrontPic = picUrl;
            break;
          case "settleCertBackPic":
            this.settleCertBackPic = picUrl;
            break;
        }

        // 如果是法人身份证，显示法人其他字段
        if (field === 'legalCertFront' || field === 'legalCertBack') {
          this.showLegalFields = true;
        }

        // 4. 检查文件大小，超过2M跳过OCR
        if (this.lastChosenFileSize > 2 * 1024 * 1024) {
          uni.showToast({
            title: '图片超过2M，无法使用OCR识别',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 5. 调用OCR识别
        uni.showLoading({title: '识别中...'});
        const ocrResult = await this.callIdCardOcr(imagePath, isFront);
        console.log('身份证OCR识别结果:', ocrResult);

        // 6. 将OCR识别结果赋值到表单字段
        if (ocrResult) {
          switch (field) {
            case "legalCertFront":
              if (ocrResult.name) {
                this.formData.legalName = ocrResult.name;
                // 只有对私法人时才设置银行账户名为法人姓名
                if (this.formData.cardInfo.cardType === '1') {
                  this.formData.cardInfo.cardName = ocrResult.name;
                }
              }
              if (ocrResult.idNumber) this.formData.legalCertNo = ocrResult.idNumber;
              if (ocrResult.address) {
                this.formData.legalAddr = ocrResult.address;
                this.formData.detailAddr = ocrResult.address;
              }
              break;
            case "legalCertBack":
              if (ocrResult.issueDate) this.formData.legalCertBeginDate = ocrResult.issueDate;
              if (ocrResult.expirationDate) {
                // 如果截止日期是长期，设置有效期类型为长期有效
                if (ocrResult.expirationDate === '长期' || ocrResult.expirationDate.includes('长期')) {
                  this.formData.legalCertValidityType = '1';
                  this.legalCertValidityIndex = 1;
                  this.formData.legalCertEndDate = '';
                } else {
                  this.formData.legalCertValidityType = '0';
                  this.legalCertValidityIndex = 0;
                  this.formData.legalCertEndDate = ocrResult.expirationDate;
                }
              }
              break;
            case "idCardFront":
              if (ocrResult.name) {
                this.formData.regName = ocrResult.name;
                this.formData.cardInfo.cardName = ocrResult.name;
              }
              if (ocrResult.idNumber) this.formData.legalCertNo = ocrResult.idNumber;
              if (ocrResult.address) this.formData.legalAddr = ocrResult.address;
              break;
            case "idCardBack":
              console.log('身份证有效期：', ocrResult.issueDate, ocrResult.expirationDate);
              if (ocrResult.issueDate) this.formData.legalCertBeginDate = ocrResult.issueDate;
              if (ocrResult.expirationDate) {
                // 如果截止日期是长期，设置有效期类型为长期有效
                if (ocrResult.expirationDate === '长期' || ocrResult.expirationDate.includes('长期')) {
                  this.formData.legalCertValidityType = '1';
                  this.legalCertValidityIndex = 1;
                  this.formData.legalCertEndDate = '';
                } else {
                  this.formData.legalCertValidityType = '0';
                  this.legalCertValidityIndex = 0;
                  this.formData.legalCertEndDate = ocrResult.expirationDate;
                }
              }
              break;
            case "settleCertFrontPic":
              // 持卡人身份证人像面 - 赋值到结算账户信息
              if (ocrResult.idNumber) this.formData.cardInfo.certNo = ocrResult.idNumber;
              break;
            case "settleCertBackPic":
              // 持卡人身份证国徽面 - 赋值到结算账户信息
              if (ocrResult.issueDate) this.formData.cardInfo.certBeginDate = ocrResult.issueDate;
              if (ocrResult.expirationDate) {
                this.formData.cardInfo.certEndDate = ocrResult.expirationDate;
                // 如果截止日期是长期，设置有效期类型为长期有效
                if (ocrResult.expirationDate === '长期' || ocrResult.expirationDate.includes('长期')) {
                  this.formData.cardInfo.certValidityType = '1';
                  this.certValidityTypeIndex = 1;
                  this.formData.cardInfo.certEndDate = '';
                } else {
                  this.formData.cardInfo.certValidityType = '0';
                  this.certValidityTypeIndex = 0;
                }
              }
              break;
          }
          this.syncDerivedFields(true);
        }
      } catch (error) {
        console.error('身份证OCR识别失败:', error);
        uni.showToast({title: 'OCR识别失败，请手动填写', icon: 'none'});
      } finally {
        uni.hideLoading();
      }
    },

    async recognizeBankCard(imagePath) {
      try {
        uni.showLoading({title: '上传中...'});

        // 1. 先上传图片到文件服务器保存
        let uploadResult;
        try {
          uploadResult = await this.uploadFile(imagePath, "temp");
          console.log('银行卡上传结果:', uploadResult);
        } catch (uploadError) {
          console.error("银行卡图片上传失败:", uploadError);
          uni.showToast({
            title: uploadError.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 2. 更新图片预览
        this.bankCardPic = imageUtil.getImageUrl(uploadResult.url);
        this.touchedBankCardPic = true;
        // 显示结算账户其他字段
        this.showSettleFields = true;
        this.syncDerivedFields();

        // 3. 检查文件大小，超过2M跳过OCR
        if (this.lastChosenFileSize > 2 * 1024 * 1024) {
          uni.showToast({
            title: '图片超过2M，无法使用OCR识别',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 4. 调用OCR识别
        uni.showLoading({title: '识别中...'});
        const ocrResult = await this.callBankCardOcr(imagePath);
        console.log('银行卡OCR识别结果:', ocrResult);

        // 5. 将OCR识别结果赋值到表单字段
        if (ocrResult) {
          if (ocrResult.bankCardNumber) this.formData.cardInfo.cardNo = ocrResult.bankCardNumber;
          this.syncDerivedFields(true);
        }
      } catch (error) {
        console.error('银行卡OCR识别失败:', error);
        uni.showToast({title: 'OCR识别失败，请手动填写', icon: 'none'});
      } finally {
        uni.hideLoading();
      }
    },

    // 判断是否是有效的日期格式
    isValidDateFormat(dateStr) {
      if (!dateStr || typeof dateStr !== 'string') return false;
      // 排除包含特殊字符的情况（如 ******、长期、永久等）
      if (/[*]/.test(dateStr)) return false;
      if (dateStr.includes('长期') || dateStr.includes('永久')) return false;
      // 检查是否包含年月日关键字或日期分隔符
      return /\d{4}/.test(dateStr) && (/年|月|日|-|\//.test(dateStr));
    },

    handleBack() {
      uni.navigateBack();
    },

    // 设置字段错误状态
    setFieldError(field, message) {
      // 注意：不使用 this.$set，因为可能被 http.js 覆盖
      // 直接创建新对象触发响应式更新
      this.errorFields = { ...this.errorFields, [field]: message };
    },

    // 清除字段错误状态
    clearFieldError(field) {
      // 注意：不使用 this.$delete，因为它被 http.js 覆盖成了 HTTP DELETE 请求
      if (this.errorFields[field]) {
        const newErrorFields = { ...this.errorFields };
        delete newErrorFields[field];
        this.errorFields = newErrorFields;
      }
    },

    // 清除所有错误状态
    clearAllErrors() {
      this.errorFields = {};
    },

    // 滚动到第一个错误字段
    scrollToFirstError(firstErrorField) {
      this.$nextTick(() => {
        const query = uni.createSelectorQuery().in(this);
        query.select(`#field-${firstErrorField}`).boundingClientRect(rect => {
          if (rect) {
            uni.pageScrollTo({
              scrollTop: rect.top - 100,
              duration: 300
            });
          }
        }).exec();
      });
    },

    // 表单验证
    validateForm() {
      console.log(this.formData);
      // 清除之前的错误
      this.clearAllErrors();

      // ========== 模块1：商户类型 ==========
      if (!this.selectedType) {
        this.setFieldError('selectedType', '请选择商户类型');
        this.showModuleError('商户类型', ['选择商户类型']);
        return false;
      }

      // ========== 模块2：营业执照信息 ==========
      // 营业执照模块始终显示，但其他字段可能隐藏（showLicenseFields 控制）
      const licenseErrors = [];
      let firstLicenseField = null;

      const addLicenseError = (field, message) => {
        licenseErrors.push(message);
        this.setFieldError(field, message);
        if (!firstLicenseField) firstLicenseField = field;
      };

      // 照片上传始终验证
      if (!this.licensePic) addLicenseError('licensePic', '上传营业执照照片');

      // 只有当其他字段显示时才验证（showLicenseFields 控制）
      if (this.showLicenseFields) {
        if (!this.formData.regName) addLicenseError('regName', '填写商户名称');
        if (this.selectedType === 'enterprise' && !this.formData.entType) {
          addLicenseError('entType', '选择公司类型');
        }
        if (!this.formData.mcc) addLicenseError('mcc', '选择所属行业(MCC)');
        if (!this.formData.wxAipayMcc) addLicenseError('wxAipayMcc', '选择微信支付宝类目');
        if (!this.formData.ylMcc) addLicenseError('ylMcc', '选择银联银行卡类目');
        if (!this.formData.licenseCode) addLicenseError('licenseCode', '填写证照编号');
        if (!this.formData.licenseValidityType) addLicenseError('licenseValidityType', '选择证照有效期类型');
        if (!this.formData.licenseBeginDate) addLicenseError('licenseBeginDate', '选择证照有效期开始日期');
        if (this.formData.licenseValidityType !== '1' && !this.formData.licenseEndDate) {
          addLicenseError('licenseEndDate', '选择证照有效期截止日期');
        }
        // 证照截止日期校验
        if (this.formData.licenseValidityType !== '1' && this.formData.licenseEndDate) {
          const today = new Date();
          today.setHours(0, 0, 0, 0);
          const licenseEndDate = new Date(this.formData.licenseEndDate);
          if (licenseEndDate <= today) {
            addLicenseError('licenseEndDate', '证照有效期截止日期不能等于或早于今日');
          }
        }
        if (!this.formData.foundDate) addLicenseError('foundDate', '选择成立时间');
        if (!this.formData.regCapital) {
          addLicenseError('regCapital', '填写注册资本');
        } else if (!/^[\d]+(\.[\d]+)?$/.test(this.formData.regCapital)) {
          addLicenseError('regCapital', '注册资本必须是数字格式');
        }
        if (!this.formData.regDistrictId) addLicenseError('regDistrictId', '选择注册区域');
        if (!this.formData.regDetail) addLicenseError('regDetail', '填写注册地址');
        if (!this.formData.districtId) addLicenseError('districtId', '选择经营区域');
        if (!this.formData.detailAddr) addLicenseError('detailAddr', '填写经营详细地址');
      }

      if (licenseErrors.length > 0) {
        this.$forceUpdate();
        this.showModuleError('营业执照信息', licenseErrors);
        if (firstLicenseField) this.scrollToFirstError(firstLicenseField);
        return false;
      }

      // ========== 模块3：法人信息 ==========
      // 只有当模块显示时才验证（showLegalSection 控制）
      if (this.showLegalSection) {
        const legalErrors = [];
        let firstLegalField = null;

        const addLegalError = (field, message) => {
          legalErrors.push(message);
          this.setFieldError(field, message);
          if (!firstLegalField) firstLegalField = field;
        };

        // 照片上传始终验证（模块显示时）
        if (!this.legalCertFrontPic) addLegalError('legalCertFrontPic', '上传法人身份证人像面');
        if (!this.legalCertBackPic) addLegalError('legalCertBackPic', '上传法人身份证国徽面');

        // 只有当其他字段显示时才验证（showLegalFields 控制）
        if (this.showLegalFields) {
          if (!this.formData.legalName) addLegalError('legalName', '填写法人姓名');
          if (!this.formData.legalCertType) addLegalError('legalCertType', '选择法人证件类型');
          if (!this.formData.legalCertNo) {
            addLegalError('legalCertNo', '填写法人证件号码');
          } else if (!validateIdCard(this.formData.legalCertNo)) {
            addLegalError('legalCertNo', '法人证件号码格式错误');
          }
          if (!this.formData.legalAddr) addLegalError('legalAddr', '填写法人证件地址');
          if (!this.formData.legalCertBeginDate) addLegalError('legalCertBeginDate', '选择法人证件有效期开始日期');
          if (this.formData.legalCertValidityType !== '1' && !this.formData.legalCertEndDate) {
            addLegalError('legalCertEndDate', '选择法人证件有效期截止日期');
          }
          // 法人证件日期校验
          if (this.formData.legalCertBeginDate && this.formData.legalCertEndDate && this.formData.legalCertValidityType !== '1') {
            const beginDate = new Date(this.formData.legalCertBeginDate);
            const endDate = new Date(this.formData.legalCertEndDate);
            const today = new Date();
            today.setHours(0, 0, 0, 0);
            if (beginDate >= endDate) {
              addLegalError('legalCertBeginDate', '法人证件有效期开始日期不能晚于或等于截止日期');
            }
            if (endDate <= today) {
              addLegalError('legalCertEndDate', '法人证件有效期截止日期不能等于或早于今日');
            }
          }
        }

        if (legalErrors.length > 0) {
          this.$forceUpdate();
          this.showModuleError('法人信息', legalErrors);
          if (firstLegalField) this.scrollToFirstError(firstLegalField);
          return false;
        }
      }

      // ========== 模块4：银行卡信息 ==========
      // 只有当模块显示时才验证（showSettleSection 控制）
      if (this.showSettleSection) {
        const bankErrors = [];
        let firstBankField = null;

        const addBankError = (field, message) => {
          bankErrors.push(message);
          this.setFieldError(field, message);
          if (!firstBankField) firstBankField = field;
        };

        // 根据账户类型校验和提示
        const cardType = this.formData.cardInfo.cardType;
        let bankModuleName = '银行卡信息';

        // 照片上传始终验证（模块显示时）
        if (cardType === '0') {
          // 对公账户
          bankModuleName = '银行卡信息（对公账户）';
          if (!this.bankCardPic) addBankError('bankCardPic', '上传开户许可证');
        } else if (cardType === '1') {
          // 对私法人账户
          bankModuleName = '银行卡信息（对私法人）';
          if (!this.bankCardPic) addBankError('bankCardPic', '上传结算卡正面照片');
          if (!this.settleCertFrontPic) addBankError('settleCertFrontPic', '上传持卡人身份证人像面');
          if (!this.settleCertBackPic) addBankError('settleCertBackPic', '上传持卡人身份证国徽面');
        } else if (cardType === '2') {
          // 对私非法人账户
          bankModuleName = '银行卡信息（对私非法人）';
          if (!this.bankCardPic) addBankError('bankCardPic', '上传结算卡正面照片');
          if (!this.settleCertFrontPic) addBankError('settleCertFrontPic', '上传持卡人身份证人像面');
          if (!this.settleCertBackPic) addBankError('settleCertBackPic', '上传持卡人身份证国徽面');
          if (!this.authEntrustPic) addBankError('authEntrustPic', '上传授权委托书');
        }

        // 只有当其他字段显示时才验证（showSettleFields 控制）
        if (this.showSettleFields) {
          if (cardType === '0') {
            // 对公账户特有字段
            if (!this.formData.cardInfo.cardName) addBankError('cardName', '填写银行账户名');
            if (!this.formData.cardInfo.cardNo) addBankError('cardNo', '填写银行账号');
            if (!this.formData.cardInfo.areaId) addBankError('cardAreaId', '选择银行所在市');
            if (!this.formData.cardInfo.branchCode) addBankError('branchCode', '填写联行号');
            if (this.isOpenLicenceNoRequired && !this.formData.openLicenceNo) {
              addBankError('openLicenceNo', '填写基本存款账户编号');
            }
          } else if (cardType === '1' || cardType === '2') {
            // 对私法人/非法人账户通用字段
            if (!this.formData.cardInfo.cardName) addBankError('cardName', '填写银行账户名');
            if (!this.formData.cardInfo.cardNo) addBankError('cardNo', '填写银行账号');
            if (!this.formData.cardInfo.areaId) addBankError('cardAreaId', '选择银行所在市');
            // 对私特有字段
            if (!this.formData.cardInfo.certNo) addBankError('certNo', '填写持卡人证件号码');
            if (!this.formData.cardInfo.certValidityType) addBankError('certValidityType', '选择持卡人证件有效期类型');
            if (!this.formData.cardInfo.certBeginDate) addBankError('certBeginDate', '选择持卡人证件有效期开始日期');
            if (this.formData.cardInfo.certValidityType === '0' && !this.formData.cardInfo.certEndDate) {
              addBankError('certEndDate', '选择持卡人证件有效期截止日期');
            }
          }
        }

        if (bankErrors.length > 0) {
          this.$forceUpdate();
          this.showModuleError(bankModuleName, bankErrors);
          if (firstBankField) this.scrollToFirstError(firstBankField);
          return false;
        }
      }

      // ========== 模块5：经营信息 ==========
      // 只有当模块显示时才验证（showBusinessSection 控制）
      if (this.showBusinessSection) {
        const businessErrors = [];
        let firstBusinessField = null;

        const addBusinessError = (field, message) => {
          businessErrors.push(message);
          this.setFieldError(field, message);
          if (!firstBusinessField) firstBusinessField = field;
        };

        if (!this.formData.shortName) {
          addBusinessError('shortName', '填写商户简称');
        } else if (this.formData.shortName.length < 4 || this.formData.shortName.length > 32) {
          addBusinessError('shortName', '商户简称最少4字符，最长32字符');
        }
        if (!this.formData.contactMobileNo) {
          addBusinessError('contactMobileNo', '填写联系人手机号');
        } else if (!validatePhone(this.formData.contactMobileNo)) {
          addBusinessError('contactMobileNo', '手机号格式错误');
        }
        if (!this.formData.contactEmail) addBusinessError('contactEmail', '填写电子邮箱');
        if (!this.formData.provId) addBusinessError('provId', '选择经营省');
        if (!this.formData.areaId) addBusinessError('areaId', '选择经营市');

        if (businessErrors.length > 0) {
          this.$forceUpdate();
          this.showModuleError('经营信息', businessErrors);
          if (firstBusinessField) this.scrollToFirstError(firstBusinessField);
          return false;
        }
      }

      // ========== 模块6：店铺照片 ==========
      // 只有当模块显示时才验证（showStoreSection 控制）
      if (this.showStoreSection) {
        const storeErrors = [];
        let firstStoreField = null;

        const addStoreError = (field, message) => {
          storeErrors.push(message);
          this.setFieldError(field, message);
          if (!firstStoreField) firstStoreField = field;
        };

        const headerPhoto = this.storePhotos.find(p => p.field === 'storeHeaderPic');
        const indoorPhoto = this.storePhotos.find(p => p.field === 'storeIndoorPic');
        const cashierPhoto = this.storePhotos.find(p => p.field === 'storeCashierDeskPic');

        if (!headerPhoto || !headerPhoto.url) addStoreError('storeHeaderPic', '上传门头照片');
        if (!indoorPhoto || !indoorPhoto.url) addStoreError('storeIndoorPic', '上传店内照片');
        if (!cashierPhoto || !cashierPhoto.url) addStoreError('storeCashierDeskPic', '上传收银台照片');

        if (storeErrors.length > 0) {
          this.$forceUpdate();
          this.showModuleError('店铺照片', storeErrors);
          if (firstStoreField) this.scrollToFirstError(firstStoreField);
          return false;
        }
      }

      return true;
    },

    // 显示模块错误提示（每个字段一行，带序号）
    showModuleError(moduleName, errors) {
      this.errorModalTitle = `请完善【${moduleName}】`;
      this.errorModalList = errors;
      this.$refs.errorPopup.open();
    },
    // 关闭错误提示弹窗
    closeErrorModal() {
      this.$refs.errorPopup.close();
    },
    // 图片选择方法
    async chooseImage(field) {
      try {
        const res = await uni.chooseImage({
          count: 1,
          sizeType: ["original"],
          sourceType: ["album", "camera"],
          // #ifdef H5
          accept: "image/*",
          // #endif
        });

        if (res.tempFilePaths.length > 0) {
          const tempFilePath = res.tempFilePaths[0];
          // 保存文件大小用于OCR判断
          const fileSize = res.tempFiles && res.tempFiles[0] ? res.tempFiles[0].size : 0;
          // 检查文件大小，限制2M
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({
              title: "图片大小不能超过2M",
              icon: "none",
            });
            return null;
          }
          this.lastChosenFileSize = fileSize;

          switch (field) {
            case "license":
              this.licensePic = tempFilePath;
              break;
            case "legalCertFront":
              this.legalCertFrontPic = tempFilePath;
              this.touchedLegalCertFrontPic = true;
              this.syncDerivedFields();
              break;
            case "legalCertBack":
              this.legalCertBackPic = tempFilePath;
              this.touchedLegalCertBackPic = true;
              this.syncDerivedFields();
              break;
            case "idCardFront":
              this.idCardFrontPic = tempFilePath;
              break;
            case "idCardBack":
              this.idCardBackPic = tempFilePath;
              break;
            case "bankCard":
              this.bankCardPic = tempFilePath;
              this.touchedBankCardPic = true;
              this.syncDerivedFields();
              break;
            case "regAcctPic":
              this.regAcctPic = tempFilePath;
              this.touchedRegAcctPic = true;
              break;
            case "settleCertFrontPic":
              this.settleCertFrontPic = tempFilePath;
              this.touchedSettleCertFrontPic = true;
              break;
            case "settleCertBackPic":
              this.settleCertBackPic = tempFilePath;
              this.touchedSettleCertBackPic = true;
              break;
            case "authEntrustPic":
              this.authEntrustPic = tempFilePath;
              break;
          }

          return tempFilePath;
        }
      } catch (error) {
        console.error("选择图片失败:", error);
        uni.showToast({
          title: "选择图片失败",
          icon: "none",
        });
      }
      return null;
    },

    // 上传营业执照照片
    async uploadLicensePic() {
      const res = await this.chooseImage("license");
      if (res) {
        this.licensePic = res;
        // 营业执照OCR识别
        await this.recognizeBusinessLicense(res);
      }
    },

    async uploadStorePhoto(index) {
      const res = await this.chooseImage("temp");
      if (res) {
        console.log("res:", res)
        this.uploadFile(res).then(result => {
          this.formData[this.storePhotos[index].field] = imageUtil.getImageUrl(result.path);
          uni.hideLoading();
        }).catch(error => {
          console.log("error:", error)
          uni.showToast({title: "上传失败", icon: "none"});
          uni.hideLoading();
        })
        this.storePhotos[index].url = res;
      }
    },

    deleteStorePhoto(index) {
      this.storePhotos[index].url = "";
    },
    deleteLicensePic() {
      this.licensePic = '';
    },

    compressImage(tempFilePath) {
      return new Promise((resolve) => {
        // #ifdef MP-WEIXIN
        uni.compressImage({
          src: tempFilePath,
          quality: 80,
          success: (res) => {
            resolve(res.tempFilePath);
          },
          fail: () => {
            resolve(tempFilePath);
          },
        });
        // #endif
        // #ifndef MP-WEIXIN
        resolve(tempFilePath);
        // #endif
      });
    },
    async submitForm() {
      if (!this.validateForm() || this.isSubmitting) return;

      this.isSubmitting = true;

      try {
        // 上传所有图片并获取图片字段
        uni.showLoading({ title: '正在上传资料...', mask: true });
        const imageFields = await this.uploadAllImages();
        uni.hideLoading();

        // 构建提交数据
        this.syncDerivedFields();
        const submitData = this.buildSubmitData(imageFields);

        // 提交表单到后端接口（禁用自动 Toast，由 catch 块显示 Modal）
        let response;
        uni.showLoading({ title: '正在提交...', mask: true });
        try {
          if (this.isEdit && this.huifuId) {
            // 编辑模式：调用修改接口
            submitData.huifu_id = this.huifuId;
            response = await safeApiCall(this.$post, `/merchant/onboard/modify/${this.selectedType.toUpperCase()}`, submitData, {
              showError: false
            });
          } else {
            // 新增模式：统一使用企业接口提交
            response = await safeApiCall(this.$post, "/merchant/onboard/enterprise", submitData, {
              showError: false
            });
          }
        } finally {
          uni.hideLoading();
        }

        uni.showToast({
          title: "提交成功",
          icon: "success",
        });

        // 提交成功后立即跳转到审核状态页面（后端已异步处理，无需等待）
        setTimeout(() => {
          uni.redirectTo({
            url: `/subpages/maincertification/AuditStatus?type=${this.selectedType}`,
          });
        }, 800);
      } catch (error) {
        console.error("提交失败:", error);
        // 从多个可能的字段获取错误详情
        const errorMsg = error.message ||
                         error.data?.message ||
                         error.data?.resp_desc ||   // 汇付API错误描述
                         error.data?.msg ||
                         "提交失败，请重试";
        uni.showModal({
          title: '提交失败',
          content: errorMsg,
          showCancel: false,
          confirmText: '我知道了'
        });
      } finally {
        this.isSubmitting = false;
      }
    },

    // 上传所有图片
    async uploadAllImages() {
      const uploadTasks = [];
      const imageFields = {};

      console.log('this.selectedType', this.selectedType)
      // 根据商户类型上传不同的图片
      if (this.selectedType === 'enterprise') {
        this.addUploadTask(uploadTasks, this.licensePic, "licensePic");
        this.addUploadTask(uploadTasks, this.legalCertFrontPic, "legalCertFrontPic");
        this.addUploadTask(uploadTasks, this.legalCertBackPic, "legalCertBackPic");
      } else if (this.selectedType === 'individual') {
        this.addUploadTask(uploadTasks, this.licensePic, "licensePic");
        this.addUploadTask(uploadTasks, this.idCardFrontPic, "idCardFrontPic");
        this.addUploadTask(uploadTasks, this.idCardBackPic, "idCardBackPic");
      }



      // 银行卡照片
      this.addUploadTask(uploadTasks, this.bankCardPic, "bankCardPic");

      // 对公账户需要开户许可证
      if (this.formData.cardInfo.cardType === '0') {
        this.addUploadTask(uploadTasks, this.regAcctPic, "regAcctPic");
      }

      // 对私结算时需要的额外图片
      if (this.formData.cardInfo.cardType !== '0') {
        // 持卡人身份证照片
        this.addUploadTask(uploadTasks, this.settleCertFrontPic, "settleCertFrontPic");
        this.addUploadTask(uploadTasks, this.settleCertBackPic, "settleCertBackPic");
        // 对私非法人需要授权委托书
        if (this.formData.cardInfo.cardType === '2') {
          this.addUploadTask(uploadTasks, this.authEntrustPic, "authEntrustPic");
        }
      }

      // 店铺照片
      for (const photo of this.storePhotos) {
        this.addUploadTask(uploadTasks, photo.url, photo.field);
      }

      // 等待所有图片上传完成
      const uploadResults = await Promise.all(uploadTasks);
      uploadResults.forEach((result) => {
        if (result) {
          imageFields[result.field] = result.url;
        }
      });
      console.log("imageFields:", imageFields)
      return imageFields;
    },

    // 添加上传任务
    addUploadTask(tasks, imageUrl, fieldName) {
      console.log("addUploadTask", this.formData[fieldName], imageUrl, fieldName)
      if (imageUrl && imageUrl.indexOf('http') === -1) {
        tasks.push(this.uploadFile(imageUrl, fieldName));
      }
    },

    // 构建提交数据
    buildSubmitData(imageFields) {
      // 格式化 cardInfo 中的日期字段
      const formattedCardInfo = {
        ...this.formData.cardInfo,
        certBeginDate: this.formatDate(this.formData.cardInfo.certBeginDate),
      };
      // 只有非长期有效时才添加 certEndDate（长期有效时不传该字段）
      if (this.formData.cardInfo.certValidityType !== '1') {
        formattedCardInfo.certEndDate = this.formatDate(this.formData.cardInfo.certEndDate);
      } else {
        // 长期有效时删除 certEndDate 字段
        delete formattedCardInfo.certEndDate;
      }
      // 对公账户（cardType: "0"）不需要持卡人证件信息，移除这些字段
      if (this.formData.cardInfo.cardType === '0') {
        delete formattedCardInfo.certType;
        delete formattedCardInfo.certNo;
        delete formattedCardInfo.certValidityType;
        delete formattedCardInfo.certBeginDate;
        delete formattedCardInfo.certEndDate;
        delete formattedCardInfo.mp;
      }

      // 删除仅用于前端显示的字段，不提交到后端
      delete formattedCardInfo.branchName;
      delete formattedCardInfo.bankCode;
      delete formattedCardInfo.bankName;

      // 基础数据
      const submitData = {
        applyNo: this.formData.applyNo,
        req_seq_id: this.generateReqSeqId(),
        req_date: this.getCurrentDate(),
        upper_huifu_id: "6666000169961295",
        reg_name: this.formData.regName,
        short_name: this.formData.shortName,
        receipt_name: this.formData.receiptName,
        ent_type: this.selectedType === 'enterprise' ? this.formData.entType : "5",
        mcc: this.formData.mcc,
        wx_aipay_mcc: this.formData.wxAipayMcc,      // 微信支付宝类目
        yl_mcc: this.formData.ylMcc,                  // 银联银行卡类目
        scene_type: this.formData.sceneType,
        prov_id: this.formData.provId,
        area_id: this.formData.areaId,
        district_id: this.formData.districtId,
        contact_mobile_no: this.formData.contactMobileNo,
        contact_email: this.formData.contactEmail,
        card_info: JSON.stringify(formattedCardInfo),
        // 结算与取现配置 - 编辑模式需要额外字段
        // settle_config: 新增时不传，编辑时传且 settle_status 固定为 "0"（关闭）
        // 【恢复说明】如需恢复，将下面的注释取消，并将 settle_status 改回 "1"
        ...(this.isEdit ? {
          settle_config: {
            ...this.settleConfig,
            settle_status: "0",                                   // 固定为 0（关闭），恢复时改为 "1"
            fixed_ratio: this.settleConfig.fixed_ratio || "0.05",
            constant_amt: this.settleConfig.constant_amt || "0.00",
          }
        } : {}),
        /* 原始代码 - 恢复时使用
        settle_config: this.isEdit ? {
          ...this.settleConfig,
          settle_status: "1",                                   // 修改时必填：1=开通
          fixed_ratio: this.settleConfig.fixed_ratio || "0.05",        // D1时必填：节假日手续费率
          constant_amt: this.settleConfig.constant_amt || "0.00",      // D1时必填：节假日手续费固定金额
        } : this.settleConfig,
        */
        cash_config: this.isEdit ? [{
          ...this.cashConfig,
          switch_state: "1",                                    // 修改时必填：1=开通
          fee_rate: parseFloat(this.cashConfig.fee_rate) > 0 ? this.cashConfig.fee_rate : "0.05",  // 提现手续费率
          fix_amt: this.cashConfig.fix_amt || "0.00",           // 提现手续费固定金额
        }] : [this.cashConfig],
        detail_addr: this.formData.detailAddr,
        store_header_pic: this.formData.storeHeaderPic,
        store_indoor_pic: this.formData.storeIndoorPic,
        store_cashier_desk_pic: this.formData.storeCashierDeskPic,
        ...imageFields
      };

      // 根据商户类型添加特定字段
      if (this.selectedType === 'enterprise') {
        this.addEnterpriseFields(submitData, imageFields);
      } else {
        this.addIndividualFields(submitData, imageFields);
      }

      return submitData;
    },

    // 添加企业商户特有字段
    addEnterpriseFields(submitData, imageFields) {
      Object.assign(submitData, {
        // 企业基础信息
        busi_type: this.formData.busiType,
        mer_en_name: this.formData.merEnName,

        // 营业执照信息
        license_pic: imageFields.licensePic || this.licensePic,
        license_code: this.formData.licenseCode,
        license_type: this.formData.licenseType,
        license_validity_type: this.formData.licenseValidityType,
        license_begin_date: this.formatDate(this.formData.licenseBeginDate),
        // license_end_date 条件添加（见下方）
        found_date: this.formatDate(this.formData.foundDate),
        reg_capital: this.formData.regCapital,
        business_scope: this.formData.businessScope,

        // 注册地址
        reg_detail: this.formData.regDetail,
        reg_prov_id: this.formData.regProvId,
        reg_area_id: this.formData.regAreaId,
        reg_district_id: this.formData.regDistrictId,

        // 经营地址
        detail_addr: this.formData.detailAddr,

        // 法人信息
        legal_name: this.formData.legalName,
        legal_cert_type: this.formData.legalCertType,
        legal_cert_no: this.formData.legalCertNo,
        legal_cert_validity_type: this.formData.legalCertValidityType,
        legal_cert_begin_date: this.formatDate(this.formData.legalCertBeginDate),
        // legal_cert_end_date 条件添加（见下方）
        legal_addr: this.formData.legalAddr,
        legal_mobile_no: this.formData.legalMobileNo || this.formData.contactMobileNo,
        legal_cert_front_pic: imageFields.legalCertFrontPic || this.legalCertFrontPic,
        legal_cert_back_pic: imageFields.legalCertBackPic || this.legalCertBackPic,

        // 联系人信息
        contact_name: this.formData.contactName || this.formData.legalName,
        service_phone: this.formData.servicePhone || this.formData.contactMobileNo,
        sms_send_flag: this.formData.smsSendFlag,

        // 受益人列表（后端List类型，直接传数组）
        // 如果用户没有添加受益人，自动创建一个基于法人信息的默认受益人
        beneficiary_info: this.beneficiaryList.length > 0 ? this.beneficiaryList.map(item => ({
          bo_name: item.bo_name,
          bo_type: item.bo_type,
          bo_no: item.bo_no,
          bo_date_start: item.bo_date_start ? item.bo_date_start.replace(/-/g, '') : '',
          bo_dead_line: item.bo_validity_type === '1' ? '29991231' : (item.bo_deadline ? item.bo_deadline.replace(/-/g, '') : ''),
          bo_address: item.bo_address,
          bo_mobile_no: item.bo_mobile_no || '',
          final_beneficiary_mode: item.final_beneficiary_mode
        })) : [{
          // 默认受益人 = 法人
          bo_name: this.formData.legalName,
          bo_type: '00',  // 身份证
          bo_no: this.formData.legalCertNo,
          bo_date_start: this.formData.legalCertBeginDate ? this.formData.legalCertBeginDate.replace(/-/g, '') : '',
          bo_dead_line: this.formData.legalCertValidityType === '1' ? '29991231' : (this.formData.legalCertEndDate ? this.formData.legalCertEndDate.replace(/-/g, '') : ''),
          bo_address: this.formData.legalAddr,
          bo_mobile_no: this.formData.contactMobileNo || '',
          final_beneficiary_mode: 'A01'  // 直接或间接控股25%（含）以上
        }],

        // 结算卡正面
        settle_card_front_pic: imageFields.bankCardPic || this.bankCardPic,

        // 对私结算需要的额外字段
        ...(this.formData.cardInfo.cardType !== '0' ? {
          settle_cert_front_pic: imageFields.settleCertFrontPic || this.settleCertFrontPic,
          settle_cert_back_pic: imageFields.settleCertBackPic || this.settleCertBackPic,
        } : {}),

        // 对私非法人需要授权委托书
        ...(this.formData.cardInfo.cardType === '2' ? {
          auth_entrust_pic: imageFields.authEntrustPic || this.authEntrustPic,
        } : {}),

        merchantType: 'ENTERPRISE'
      });

      // 营业执照截止日期：只有非长期有效时才传（长期有效时不传该字段）
      if (this.formData.licenseValidityType !== '1') {
        submitData.license_end_date = this.formatDate(this.formData.licenseEndDate);
      }
      // 法人证件截止日期：只有非长期有效时才传（长期有效时不传该字段）
      if (this.formData.legalCertValidityType !== '1') {
        submitData.legal_cert_end_date = this.formatDate(this.formData.legalCertEndDate);
      }
      // 基本存款账户编号（对公账户时需要，特定省份必填）
      if (this.formData.cardInfo.cardType === '0' && this.formData.openLicenceNo) {
        submitData.open_licence_no = this.formData.openLicenceNo;
      }
      // 开户许可证（对公账户时需要）
      if (this.formData.cardInfo.cardType === '0') {
        if (imageFields.regAcctPic) {
          submitData.reg_acct_pic = imageFields.regAcctPic;
        } else if (this.regAcctPic) {
          submitData.reg_acct_pic = this.regAcctPic;
        }
      }
    },

    // 添加个体商户特有字段
    addIndividualFields(submitData, imageFields) {
      // 个体工商户使用与企业相同的字段结构，通过企业接口提交
      Object.assign(submitData, {
        // 企业基础信息
        ent_type: "5",
        busi_type: this.formData.busiType,
        mer_en_name: this.formData.merEnName,

        // 营业执照信息
        license_pic: imageFields.licensePic || this.licensePic,
        license_code: this.formData.licenseCode,
        license_type: this.formData.licenseType,
        license_validity_type: this.formData.licenseValidityType,
        license_begin_date: this.formatDate(this.formData.licenseBeginDate),
        // license_end_date 条件添加（见下方）
        found_date: this.formatDate(this.formData.foundDate),
        reg_capital: this.formData.regCapital,
        business_scope: this.formData.businessScope,

        // 注册地址
        reg_detail: this.formData.regDetail,
        reg_prov_id: this.formData.regProvId,
        reg_area_id: this.formData.regAreaId,
        reg_district_id: this.formData.regDistrictId,

        // 经营地址
        detail_addr: this.formData.detailAddr,

        // 法人信息
        legal_name: this.formData.legalName,
        legal_cert_type: this.formData.legalCertType,
        legal_cert_no: this.formData.legalCertNo,
        legal_cert_validity_type: this.formData.legalCertValidityType,
        legal_cert_begin_date: this.formatDate(this.formData.legalCertBeginDate),
        // legal_cert_end_date 条件添加（见下方）
        legal_addr: this.formData.legalAddr,
        legal_mobile_no: this.formData.legalMobileNo || this.formData.contactMobileNo,
        legal_cert_front_pic: imageFields.legalCertFrontPic || this.legalCertFrontPic,
        legal_cert_back_pic: imageFields.legalCertBackPic || this.legalCertBackPic,

        // 联系人信息
        contact_name: this.formData.contactName || this.formData.legalName,
        service_phone: this.formData.servicePhone || this.formData.contactMobileNo,
        sms_send_flag: this.formData.smsSendFlag,

        // 受益人列表
        beneficiary_info: this.beneficiaryList.length > 0 ? this.beneficiaryList.map(item => ({
          bo_name: item.bo_name,
          bo_type: item.bo_type,
          bo_no: item.bo_no,
          bo_date_start: item.bo_date_start ? item.bo_date_start.replace(/-/g, '') : '',
          bo_dead_line: item.bo_validity_type === '1' ? '29991231' : (item.bo_deadline ? item.bo_deadline.replace(/-/g, '') : ''),
          bo_address: item.bo_address,
          bo_mobile_no: item.bo_mobile_no || '',
          final_beneficiary_mode: item.final_beneficiary_mode
        })) : [],

        merchantType: 'INDIVIDUAL'
      });

      // 营业执照截止日期：只有非长期有效时才传（长期有效时不传该字段）
      if (this.formData.licenseValidityType !== '1') {
        submitData.license_end_date = this.formatDate(this.formData.licenseEndDate);
      }
      // 法人证件截止日期：只有非长期有效时才传（长期有效时不传该字段）
      if (this.formData.legalCertValidityType !== '1') {
        submitData.legal_cert_end_date = this.formatDate(this.formData.legalCertEndDate);
      }

      // 银行卡照片
      if (imageFields.bankCardPic) {
        submitData.settle_card_front_pic = imageFields.bankCardPic;
      } else if (this.bankCardPic) {
        submitData.settle_card_front_pic = this.bankCardPic;
      }

      // 对私结算需要的额外字段
      if (this.formData.cardInfo.cardType !== '0') {
        submitData.settle_cert_front_pic = imageFields.settleCertFrontPic || this.settleCertFrontPic;
        submitData.settle_cert_back_pic = imageFields.settleCertBackPic || this.settleCertBackPic;
      }

      // 对私非法人需要授权委托书
      if (this.formData.cardInfo.cardType === '2') {
        submitData.auth_entrust_pic = imageFields.authEntrustPic || this.authEntrustPic;
      }

      // 基本存款账户编号（对公账户时需要，特定省份必填）
      if (this.formData.cardInfo.cardType === '0' && this.formData.openLicenceNo) {
        submitData.open_licence_no = this.formData.openLicenceNo;
      }
      // 开户许可证（对公账户时需要）
      if (this.formData.cardInfo.cardType === '0') {
        if (imageFields.regAcctPic) {
          submitData.reg_acct_pic = imageFields.regAcctPic;
        } else if (this.regAcctPic) {
          submitData.reg_acct_pic = this.regAcctPic;
        }
      }

      // 店铺照片
      if (imageFields.storeHeaderPic) submitData.store_header_pic = imageFields.storeHeaderPic;
      if (imageFields.storeIndoorPic) submitData.store_indoor_pic = imageFields.storeIndoorPic;
      if (imageFields.storeCashierDeskPic) submitData.store_cashier_desk_pic = imageFields.storeCashierDeskPic;
    },

    // 生成请求流水号
    generateReqSeqId() {
      const now = new Date();
      const timestamp = now.getTime().toString();
      return timestamp + Math.random().toString(36).substr(2, 9);
    },

    // 映射后端状态到前端状态
    mapStatus(backendStatus) {
      const statusMap = {
        'SUBMITTED': 'reviewing',
        'PENDING': 'reviewing',
        'SUPPLEMENTING': 'reviewing',
        'APPROVED': 'approved',
        'REJECTED': 'rejected',
        'FROZEN': 'rejected'
      };
      return statusMap[backendStatus] || 'reviewing';
    },

    // 获取当前日期
    getCurrentDate() {
      const now = new Date();
      const year = now.getFullYear();
      const month = String(now.getMonth() + 1).padStart(2, '0');
      const day = String(now.getDate()).padStart(2, '0');
      return `${year}${month}${day}`;
    },

    // 格式化日期：YYYY-MM-DD -> yyyyMMdd
    formatDate(dateStr) {
      if (!dateStr) return '';
      return dateStr.replace(/-/g, '');
    },

    uploadFile(filePath, field) {
      return new Promise((resolve, reject) => {
        const url = "/local-file/upload";
        uni.uploadFile({
          url: baseURL + url,
          filePath,
          name: "file",
          formData: {
            path: "pictures"
          },
          success: (res) => {
            console.log('文件上传响应:', res);
            try {
              const response = JSON.parse(res.data);
              console.log('解析后的响应:', response);

              if (res.statusCode === 200 && response && response.success === true && response.data) {
                const data = response.data;
                resolve({
                  field,
                  fileId: data.storedFileName || data.originalFileName,
                  url: data.fileUrl || data.filePath,
                  path: data.filePath
                });
              } else {
                reject(new Error(response.message || '上传失败'));
              }
            } catch (error) {
              console.error('解析上传响应失败:', error, '响应数据:', res.data);
              reject(new Error('上传响应格式错误'));
            }
          },
          fail: (err) => {
            reject(err);
          },
        });
      });
    },
  },
};
</script>

<!-- 错误样式 - 不使用 scoped 以确保动态 class 生效 -->
<style lang="scss">
.form-item-error {
  border: 2rpx solid #ff4757 !important;
  border-radius: 8rpx;
  margin: 0 -10rpx;
  padding: 0 10rpx;
}
</style>

<style scoped>
.popup-container {
  background-color: #fff;
  border-radius: 16rpx 16rpx 0 0;
  padding: 20rpx;
  /* 适配 iPhone X 等底部安全区 */
  padding-bottom: env(safe-area-inset-bottom);
  padding-bottom: constant(safe-area-inset-bottom);
}

.popup-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #eee;
}

.cancel-btn,
.confirm-btn {
  width: 100rpx;
  text-align: center;
  color: #007aff;
}

.popup-title {
  font-size: 32rpx;
  font-weight: bold;
}

.popup-content {
  max-height: 500rpx;
}

.popup-item {
  padding: 30rpx 0;
  text-align: center;
}

.popup-item.selected {
  color: #007aff;
  font-weight: bold;
}

.audit-status-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 60rpx 40rpx;
  text-align: center;
  min-height: 80vh;
  justify-content: center;
}

.status-icon {
  width: 160rpx;
  height: 160rpx;
  border-radius: 50%;
  background-color: #f0f8ff;
  display: flex;
  justify-content: center;
  align-items: center;
  margin-bottom: 40rpx;
}

.status-icon.success {
  background-color: #e6ffed;
}

.status-icon.error {
  background-color: #fff2f0;
}

.status-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 20rpx;
}

.status-title.success {
  color: #07c160;
}

.status-title.error {
  color: #ee0a24;
}

.status-desc {
  font-size: 28rpx;
  color: #666;
  margin-bottom: 20rpx;
  max-width: 600rpx;
}

.status-tips {
  font-size: 24rpx;
  color: #999;
  margin-bottom: 40rpx;
}

.reject-reason {
  width: 100%;
  background-color: #fff2f0;
  padding: 20rpx;
  border-radius: 8rpx;
  margin-bottom: 40rpx;
  text-align: left;
}

.reason-label {
  font-size: 28rpx;
  color: #ee0a24;
  font-weight: bold;
  margin-bottom: 10rpx;
}

.reason-content {
  font-size: 26rpx;
  color: #666;
}

.status-btn {
  width: 600rpx;
  height: 90rpx;
  line-height: 90rpx;
  font-size: 32rpx;
  background-color: #017afe;
  color: #fff;
  border-radius: 45rpx;
  margin-top: 40rpx;
}

.status-btn:active {
  opacity: 0.8;
}

.modify-btn {
  width: 90%;
  margin: 20rpx auto 0 auto;
  background: #3576F5;
  color: #fff;
  font-size: 32rpx;
  border-radius: 99px;
  height: 80rpx;
  line-height: 80rpx;
  text-align: center;
  border: none;
  display: block;
}

.custom-modal {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(0, 0, 0, 0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.custom-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 16px;
  border-top-right-radius: 16px;
  padding: 24px 20px 20px 20px;
  box-sizing: border-box;
  animation: slideUp 0.3s;
  padding-bottom: calc(20px + env(safe-area-inset-bottom));
  padding-bottom: calc(20px + constant(safe-area-inset-bottom));
}

@keyframes slideUp {
  from {
    transform: translateY(100%);
  }
  to {
    transform: translateY(0);
  }
}

.custom-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 18px;
  height: 40px;
}

.custom-modal-title {
  font-size: 18px;
  font-weight: bold;
  flex: 1;
  text-align: center;
  z-index: 1;
  line-height: 40px;
}

.custom-modal-close {
  position: absolute;
  right: 4px;
  top: -8px;
  font-size: 22px;
  color: #999;
  padding: 0 2px;
  cursor: pointer;
  z-index: 2;
  height: 40px;
  line-height: 40px;
}

/* 编辑弹窗样式 */
.edit-popup-body {
  padding: 32rpx;
}

.edit-textarea {
  width: 100%;
  min-height: 160rpx;
  padding: 24rpx;
  font-size: 28rpx;
  border: 1rpx solid #eee;
  border-radius: 12rpx;
  box-sizing: border-box;
  background: #f8f8f8;
  line-height: 1.5;
}

/* 受益人列表样式 */
.beneficiary-list {
  padding: 0 0 20rpx 0;
}

.beneficiary-card {
  background: #fff;
  border-radius: 12rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
}

.beneficiary-card:last-child {
  margin-bottom: 0;
}

.beneficiary-card-header {
  display: flex;
  align-items: center;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.beneficiary-avatar {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: rgba(53, 118, 245, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 16rpx;
}

.beneficiary-card-header .beneficiary-name {
  flex: 1;
  font-size: 30rpx;
  font-weight: 600;
  color: #333;
}

.beneficiary-card-header .beneficiary-actions {
  display: flex;
  gap: 16rpx;
}

.beneficiary-card-header .action-btn {
  display: flex;
  align-items: center;
  font-size: 24rpx;
  padding: 8rpx 16rpx;
  border-radius: 24rpx;
  gap: 4rpx;
}

.beneficiary-card-header .action-btn.edit {
  color: #3576F5;
  background: rgba(53, 118, 245, 0.08);
}

.beneficiary-card-header .action-btn.delete {
  color: #ff4d4f;
  background: rgba(255, 77, 79, 0.08);
}

.beneficiary-card-body {
  padding-top: 20rpx;
}

.beneficiary-card-body .info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12rpx 0;
}

.beneficiary-card-body .info-label {
  font-size: 26rpx;
  color: #999;
}

.beneficiary-card-body .info-value {
  font-size: 26rpx;
  color: #333;
}

/* 旧样式保留兼容 */
.beneficiary-item {
  padding: 24rpx 0;
  border-bottom: 1rpx solid #f0f0f0;
}

.beneficiary-item:last-child {
  border-bottom: none;
}

.beneficiary-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12rpx;
}

.beneficiary-name {
  font-size: 30rpx;
  font-weight: 500;
  color: #333;
}

.beneficiary-actions {
  display: flex;
  gap: 24rpx;
}

.action-btn {
  font-size: 26rpx;
  padding: 8rpx 16rpx;
  border-radius: 8rpx;
}

.action-btn.edit {
  color: #3576F5;
  background: rgba(53, 118, 245, 0.1);
}

.action-btn.delete {
  color: #ff4d4f;
  background: rgba(255, 77, 79, 0.1);
}

.beneficiary-info {
  font-size: 26rpx;
  color: #666;
  margin-top: 8rpx;
}

.empty-tip {
  padding: 40rpx 0;
  text-align: center;
}

.empty-text {
  font-size: 26rpx;
  color: #999;
}

.beneficiary-popup {
  max-height: 80vh;
  width: 100%;
  box-sizing: border-box;
}

.beneficiary-form-scroll {
  max-height: 60vh;
  width: 100%;
  box-sizing: border-box;
  padding: 0 32rpx 30rpx 32rpx;
}

.beneficiary-form {
  width: 100%;
  box-sizing: border-box;
}

.beneficiary-form .form-item {
  display: flex;
  flex-direction: row;
  justify-content: space-between;
  align-items: center;
  padding: 24rpx 0;
  border-bottom: 1rpx solid #f0f0f0;
  width: 100%;
  box-sizing: border-box;
}

.beneficiary-form .form-item:last-child {
  border-bottom: none;
}

.beneficiary-form .form-item .form-label {
  font-size: 28rpx;
  color: #333;
  flex-shrink: 0;
  margin-right: 20rpx;
}

.beneficiary-form .form-item .form-input {
  flex: 1;
  height: 60rpx;
  font-size: 28rpx;
  text-align: right;
  background: transparent;
  border: none;
  min-width: 0;
}

.beneficiary-form .form-item .picker {
  flex: 1;
  height: 60rpx;
  line-height: 60rpx;
  font-size: 28rpx;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  background: transparent;
  min-width: 0;
}

.beneficiary-form .form-item .picker text {
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.beneficiary-form .form-item .picker .uni-icons {
  margin-left: 8rpx;
  flex-shrink: 0;
}

/* 错误提示弹窗样式 */
.error-modal {
  width: 600rpx;
  padding: 40rpx;
  background: #fff;
  border-radius: 20rpx;
}
.error-modal-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  text-align: center;
  margin-bottom: 30rpx;
}
.error-modal-content {
  max-height: 500rpx;
  overflow-y: auto;
}
.error-item {
  display: flex;
  align-items: flex-start;
  padding: 16rpx 0;
  border-bottom: 1px solid #f5f5f5;
}
.error-item:last-child {
  border-bottom: none;
}
.error-index {
  color: #ee0a24;
  font-size: 28rpx;
  margin-right: 10rpx;
  flex-shrink: 0;
}
.error-text {
  color: #666;
  font-size: 28rpx;
  line-height: 1.5;
}
.error-modal-footer {
  margin-top: 30rpx;
}
.error-modal-btn {
  width: 100%;
  height: 80rpx;
  line-height: 80rpx;
  background: linear-gradient(90deg, #3b82f6, #1d4ed8);
  color: #fff;
  font-size: 30rpx;
  border-radius: 40rpx;
  border: none;
}
</style>

<style lang="scss" scoped>
/* 样式部分与企业版相同，可以根据需要微调 */
.container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  box-sizing: border-box;
}

.nav-bar {
  // color: #fff;

  .nav-content {
    display: flex;
    justify-content: center;
    align-items: center;
    padding: 30rpx;
    position: relative;
    height: 44px;

    .back-btn {
      position: absolute;
      left: 30rpx;
      display: flex;
      align-items: center;
    }

    .nav-title {
      font-size: 36rpx;
      font-weight: bold;
    }
  }
}

.progress-container {
  padding: 20rpx 30rpx;
  background-color: #fff;

  .progress-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    position: relative;

    &::before {
      content: "";
      position: absolute;
      top: 50%;
      left: 30rpx;
      right: 30rpx;
      height: 4rpx;
      background-color: #eee;
      z-index: 1;
    }

    .progress-item {
      display: flex;
      flex-direction: column;
      align-items: center;
      z-index: 2;
      position: relative;

      .step-number {
        width: 50rpx;
        height: 50rpx;
        border-radius: 50%;
        background-color: #eee;
        color: #999;
        display: flex;
        justify-content: center;
        align-items: center;
        font-size: 28rpx;
        margin-bottom: 10rpx;
        border: 2rpx solid #eee;
      }

      .step-title {
        font-size: 24rpx;
        color: #999;
        white-space: nowrap;
      }

      &.active {
        .step-number {
          background-color: #09b9a6;
          color: #fff;
          border-color: #09b9a6;
        }

        .step-title {
          color: #09b9a6;
        }
      }

      &.current {
        .step-number {
          border: 2rpx solid #09b9a6;
          background-color: #fff;
          color: #09b9a6;
        }
      }
    }
  }
}

.content {
  flex: 1;
  overflow: hidden;
  padding: 20rpx;
  box-sizing: border-box;

  /* #ifdef H5 */
  ::v-deep ::-webkit-scrollbar {
    display: none;
    width: 0 !important;
    height: 0 !important;
    -webkit-appearance: none;
    background: transparent;
  }

  /* #endif */
}

.form-container {
  padding-bottom: 120rpx;
}

.section-title {
  margin-top: 30px;
  font-size: 24rpx;
  font-weight: bold;
  margin-bottom: 30rpx;
  color: #979797;
  position: relative;
  padding-left: 20rpx;
  display: flex;
  justify-content: space-between;
  align-items: center;

  &::before {
    content: "";
    position: absolute;
    left: 0;
    top: 50%;
    transform: translateY(-50%);
    width: 8rpx;
    height: 30rpx;
    // background-color: #09b9a6;
    border-radius: 4rpx;
  }

  .add-btn {
    font-size: 26rpx;
    color: #3576F5;
    font-weight: normal;
  }

  .required {
    color: #ff4757;
    margin-left: 4rpx;
  }
}

.section {
  margin-bottom: 20rpx;
  background-color: #fff;
  border-radius: 12rpx;
  padding: 30rpx;
}

.form-item {
  //   margin-bottom: 30rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 5px;
  margin-bottom: 5px;

  .form-label {
    font-size: 28rpx;
    color: #666;
    line-height: 80rpx;

    .required {
      color: #ff4757;
      margin-left: 4rpx;
    }

    .template-link {
      color: #017afe;
      font-size: 24rpx;
      margin-left: 20rpx;
      text-decoration: underline;
    }
  }

  .form-input {
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
    border-radius: 8rpx;
    padding: 0 20rpx;
    text-align: right;
  }

  .form-input-marquee {
    flex: 1;
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
    overflow: hidden;
    text-align: right;
    padding-right: 20rpx;

    .marquee-wrapper {
      display: inline-block;
      max-width: 100%;
      overflow: hidden;
      white-space: nowrap;
    }

    .marquee-text {
      display: inline-block;
      color: #333;
    }

    .marquee-animate {
      animation: marqueeScroll 8s linear infinite;
      padding-right: 50rpx;
    }

    .placeholder-text {
      color: #999;
    }
  }

  @keyframes marqueeScroll {
    0% {
      transform: translateX(0);
    }
    100% {
      transform: translateX(-50%);
    }
  }

  .form-textarea {
    width: 480rpx;
    min-height: 80rpx;
    font-size: 30rpx;
    border-radius: 8rpx;
    padding: 10rpx 20rpx;
    text-align: left;
    background-color: #f8f8f8;
    line-height: 1.5;
  }

  .form-item-textarea {
    align-items: flex-start;

    .form-label {
      line-height: 80rpx;
    }
  }

  .picker {
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
    border-radius: 8rpx;
    padding: 0 20rpx;
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .date-range {
    display: flex;
    align-items: center;

    .date-picker {
      flex: 1;
      height: 80rpx;
      line-height: 80rpx;
      font-size: 30rpx;
      border: 1rpx solid #eee;
      border-radius: 8rpx;
      padding: 0 20rpx;
      background-color: #f9f9f9;
      text-align: center;
      color: #999;
    }

    text {
      margin: 0 20rpx;
      color: #666;
    }
  }
}

.photo-upload-tips {
  font-size: 24rpx;
  color: #999;
  margin-bottom: 20rpx;
}

.photo-upload {
  display: flex;
  justify-content: space-between;

  .upload-item {
    width: 48%;
    min-width: 100px;
    margin-right: 10rpx;

    &.single {
      width: 100%;
    }

    .upload-box {
      height: 200rpx;
      border: 1rpx dashed #ccc;
      border-radius: 8rpx;
      display: flex;
      justify-content: center;
      align-items: center;
      background-color: #f9f9f9;
      position: relative;
      overflow: hidden;

      .id-card-image {
        width: 100%;
        height: 100%;
      }

      .upload-placeholder {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        height: 120px;
        // border: 1px dashed #017afe;
        border-radius: 12px;
        background-color: #f8f8f8;
        transition: all 0.3s ease;
      }

      .id-card-image {
        width: 100%;
        height: 100%;
        object-fit: cover;
        border-radius: 8rpx;
      }

      .license-image {
        width: 100%;
        height: 100%;
        object-fit: cover;
        border-radius: 8rpx;
      }

      //   .upload-placeholder:hover {
      //     background-color: #e6f7f7;
      //   }

      .upload-text {
        margin-top: 8px;
        font-size: 14px;
        color: #017afe;
      }

      .doc-placeholder {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        width: 100%;
        height: 100%;
        background-color: #f0f7ff;
        border-radius: 8rpx;

        .doc-text {
          margin-top: 8px;
          font-size: 12px;
          color: #017afe;
          max-width: 90%;
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
          text-align: center;
        }
      }

      .upload-tip {
        font-size: 24rpx;
        color: #999;
        margin-top: 10rpx;
      }

      .upload-image {
        width: 100%;
        height: 100%;
        object-fit: cover;
        border-radius: 8rpx;
      }

      .delete-icon {
        display: none;
      }
    }
  }
}

// 单张图片上传样式
.photo-upload.single-upload {
  justify-content: flex-start;

  .upload-item {
    width: 48%;
    min-width: 280rpx;
    max-width: 320rpx;
  }
}

.photo-upload-grid {
  display: flex;
  flex-wrap: wrap;
  //   margin: -10rpx;

  .grid-item {
    width: 33.33%;
    padding: 10rpx;
    box-sizing: border-box;

    .photo-title {
      font-size: 24rpx;
      color: #666;
      text-align: center;
      margin-bottom: 10rpx;

      .required {
        color: #ff4757;
        margin-left: 4rpx;
      }
    }

    .upload-box {
      height: 180rpx;
      border: 1rpx dashed #ccc;
      border-radius: 8rpx;
      display: flex;
      justify-content: center;
      align-items: center;
      background-color: #f9f9f9;
      position: relative;
      overflow: hidden;

      .store-image {
        width: 100%;
        height: 100%;
      }

      .delete-icon {
        display: none;
      }
    }
  }
}

.footer {
  padding: 20rpx 30rpx;
  background-color: #fff;
  border-top: 1rpx solid #eee;

  &.footer-safe {
    //padding-bottom: constant(safe-area-inset-bottom);
    padding-bottom: env(safe-area-inset-bottom);
  }

  .btn-group {
    display: flex;
    justify-content: space-between;

    button {
      flex: 1;
      height: 90rpx;
      line-height: 90rpx;
      font-size: 32rpx;
      border-radius: 8rpx;

      &.prev-btn {
        background-color: #f8f8f8;
        color: #666;
        margin-right: 20rpx;
      }

      &.next-btn,
      &.submit-btn {
        background-color: #3576F5;
        color: #fff;
        border-radius: 99px;
      }

      &[disabled] {
        opacity: 0.6;
      }
    }
  }
}

.address-picker {
  display: flex;
  justify-content: space-between;
  gap: 10rpx;

  .picker-item {
    flex: 1;
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #eee;
    min-height: 80rpx;

    text {
      color: #333;
      font-size: 28rpx;
      flex: 1;
    }

    text:empty::before {
      content: '请选择';
      color: #999;
    }
  }
}

.no-border-select ::v-deep .uni-data-select {
  border: none !important;
}

.no-border-select ::v-deep .uni-input-input {
  border: none !important;
  box-shadow: none !important;
}

@media (min-width: 768px) {
  .container {
    max-width: 500px;
    margin: 0 auto;
  }
}

/* MCC弹窗样式 */
.picker-popup {
  background-color: #fff;
  border-radius: 24rpx 24rpx 0 0;
  max-height: 80vh;
}

.picker-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 28rpx 32rpx;
  border-bottom: 1rpx solid #eee;
}

.picker-cancel {
  color: #999;
  font-size: 28rpx;
}

.picker-title {
  font-size: 32rpx;
  font-weight: 600;
  color: #333;
}

.picker-confirm {
  color: #4880FF;
  font-size: 28rpx;
  font-weight: 500;
}

.picker-search {
  padding: 20rpx 32rpx;
  border-bottom: 1rpx solid #eee;
}

.picker-content {
  height: 60vh;
}

.mcc-list {
  padding: 0 32rpx;
}

.mcc-item {
  padding: 24rpx 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
  border-radius: 8rpx;
  margin-bottom: 8rpx;
  transition: all 0.2s ease;
}

.mcc-item.active {
  background-color: #e8f0ff;
  border-color: #4880FF;
}

.mcc-item-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8rpx;
}

.mcc-name {
  font-size: 28rpx;
  color: #333;
  font-weight: 500;
  flex: 1;
}

.mcc-code {
  font-size: 24rpx;
  color: #4880FF;
  margin-left: 16rpx;
}

.mcc-item-detail {
  margin-top: 6rpx;
}

.mcc-category {
  font-size: 24rpx;
  color: #999;
}

.empty-tip {
  text-align: center;
  padding: 60rpx 0;
  color: #999;
  font-size: 28rpx;
}

.field-hint {
  font-size: 24rpx;
  color: #999;
  padding: 8rpx 32rpx;
  margin-top: -16rpx;
}

// 地区选择器样式
.region-cascade {
  background: #fff;
}

.region-tabs {
  display: flex;
  padding: 20rpx 30rpx;
  background: #f5f5f5;
  border-bottom: 1rpx solid #eee;
  overflow-x: auto;
  white-space: nowrap;

  .region-tab {
    padding: 10rpx 30rpx;
    margin-right: 20rpx;
    font-size: 28rpx;
    color: #666;
    background: #fff;
    border-radius: 40rpx;
    flex-shrink: 0;

    &.active {
      color: #017afe;
      background: #e6f7ff;
      font-weight: 500;
    }

    &:last-child {
      margin-right: 0;
    }
  }
}

.region-list {
  padding: 20rpx 0;
}

.region-items {
  .region-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 30rpx 40rpx;
    font-size: 30rpx;
    color: #333;
    border-bottom: 1rpx solid #f0f0f0;

    &.active {
      color: #017afe;
      background: #f0f8ff;
    }

    &:active {
      background: #f5f5f5;
    }
  }
}

.region-search-list {
  padding: 20rpx 0;

  .region-search-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 30rpx 40rpx;
    font-size: 30rpx;
    color: #333;
    border-bottom: 1rpx solid #f0f0f0;

    &:active {
      background: #f5f5f5;
    }
  }
}

// 选择器文本滚动样式 - 超出长度时自动滚动
.picker-scroll {
  .scroll-text-wrapper {
    flex: 1;
    max-width: 380rpx;
    overflow: hidden;
    position: relative;
  }

  .scroll-text {
    display: inline-block;
    white-space: nowrap;
  }

  .text-scroll {
    animation: scroll-left 8s linear infinite;
    padding-right: 50rpx;
  }
}

// 跑马灯滚动动画
@keyframes scroll-left {
  0% {
    transform: translateX(0);
  }
  100% {
    transform: translateX(-50%);
  }
}
</style>
