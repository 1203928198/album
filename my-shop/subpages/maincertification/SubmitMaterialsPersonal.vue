<template>
  <view class="container gradient-bg2">
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
      <view class="nav-content">
        <view class="back-btn" @click="handleBack">
          <u-icon name="arrow-left" size="45"></u-icon>
        </view>
        <view class="nav-title">编辑资料</view>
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
      <!-- 商户类型显示 -->
      <view class="section">
        <view class="form-item">
          <view class="form-label">商户类型</view>
          <view class="form-input" style="text-align: right; color: #666;">
            个人商户
          </view>
        </view>
      </view>

      <!-- 身份证信息 -->
      <view class="section-title">身份证信息</view>

      <view class="section">
        <view class="form-item">
          <view class="form-label">身份证照片</view>
          <view class="photo-upload">
            <view class="upload-item">
              <view class="upload-box" @click="uploadIdCardFront">
                <image
                    v-if="legalCertFrontPic"
                    :src="legalCertFrontPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="legalCertFrontPic"
                    class="delete-icon"
                    @click.stop="deleteIdCardImage('front')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">身份证人像面</text>
                </view>
              </view>
            </view>
            <view class="upload-item">
              <view class="upload-box" @click="uploadIdCardBack">
                <image
                    v-if="legalCertBackPic"
                    :src="legalCertBackPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="legalCertBackPic"
                    class="delete-icon"
                    @click.stop="deleteIdCardImage('back')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">身份证国徽面</text>
                </view>
              </view>
            </view>
          </view>
        </view>
        <!-- 以下字段在上传身份证照片并解析后显示 -->
        <view class="form-item" v-if="showIdCardFields">
          <view class="form-label">姓名<text style="color: #ee0a24;">*</text></view>
          <input class="form-input" placeholder="请填写姓名" v-model="realName" @input="markTouchedAndForceSync('touchedRealName')" />
        </view>
        <view class="form-item" v-if="showIdCardFields">
          <view class="form-label">身份证号码<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写身份证号码"
              v-model="idCardNumber"
              @input="markTouchedAndForceSync('touchedIdCardNumber')"
          />
        </view>
        <view class="form-item" v-if="showIdCardFields">
          <view class="form-label">身份证地址<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写身份证地址"
              v-model="legalAddr"
              @input="markTouchedAndForceSync('touchedLegalAddr')"
          />
        </view>
        <!-- 年龄字段隐藏 -->
        <view class="form-item" v-if="false">
          <view class="form-label">年龄</view>
          <input
              class="form-input"
              placeholder="自动计算"
              v-model="idAge"
              disabled
          />
        </view>
        <view class="form-item" v-if="showIdCardFields">
          <view class="form-label">证件有效期类型</view>
          <picker mode="selector" :range="legalCertValidityOptions" :range-key="'text'" @change="onLegalCertValidityTypeChange">
            <view class="picker">
              <text>{{ legalCertValidityText || "请选择" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" v-if="showIdCardFields">
          <view class="form-label">证件有效期开始日期<text style="color: #ee0a24;">*</text></view>
          <picker mode="date" @change="onCertBeginDateChange" :value="legalCertBeginDate">
            <view class="picker">
              <text :style="{ color: legalCertBeginDate ? '#333' : '#999' }">{{ legalCertBeginDate || "请选择开始日期" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" v-if="showIdCardFields && legalCertValidityType === '0'">
          <view class="form-label">证件有效期截止日期<text style="color: #ee0a24;">*</text></view>
          <picker mode="date" @change="onCertEndDateChange" :value="legalCertEndDate">
            <view class="picker">
              <text :style="{ color: legalCertEndDate ? '#333' : '#999' }">{{ legalCertEndDate || "请选择截止日期" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <view class="form-item" v-if="showIdCardFields && legalCertValidityType === '1'">
          <view class="form-label">证件有效期</view>
          <view class="picker" style="color: #999;">
            <text>长期有效</text>
          </view>
        </view>
      </view>

      <!-- 个人信息 - 【已隐藏】手机号、电子邮箱已移到经营信息 -->
      <view v-if="false">
      <view class="section-title">个人信息</view>

      <view class="section">
        <!-- 【已隐藏】手机号已移到经营信息 -->
        <view class="form-item">
          <view class="form-label">手机号<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写手机号"
              v-model="contactMobileNo"
              @input="markTouchedAndForceSync('touchedContactMobileNo')"
              type="number"
          />
        </view>
        <!-- 【已隐藏】电子邮箱已移到经营信息 -->
        <view class="form-item">
          <view class="form-label">电子邮箱<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写电子邮箱"
              v-model="contactEmail"
          />
        </view>
        <!-- 【已隐藏】负责人职业 -->
        <view class="form-item">
          <view class="form-label">负责人职业</view>
          <picker mode="selector" :range="occupationOptions" :range-key="'text'" @change="onOccupationChange">
            <view class="picker">
              <text :style="{ color: occupationText ? '#333' : '#999' }">{{ occupationText || "请选择职业" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
      </view>
      </view>
      <!-- 结算账户信息 - 身份证信息填完后显示 -->
      <view v-if="showSettleSection">
      <view class="section-title">结算账户信息</view>

      <view class="section">
        <view class="form-item">
          <view class="form-label">结算卡正面照片<text style="color: #ee0a24;">*</text></view>
          <view class="photo-upload">
            <view class="upload-item single">
              <view class="upload-box" @click="uploadBankCard">
                <image
                    v-if="settleCardFrontPic"
                    :src="settleCardFrontPic"
                    class="id-card-image"
                    mode="aspectFill"
                ></image>
                <view
                    v-if="settleCardFrontPic"
                    class="delete-icon"
                    @click.stop="deleteImage('settleFront')"
                >
                  <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                </view>
                <view v-else class="upload-placeholder">
                  <uni-icons type="camera" size="36"></uni-icons>
                  <text class="upload-text">结算卡正面</text>
                </view>
              </view>
            </view>
          </view>
        </view>
        <!-- 【已隐藏】户名 - 自动=身份证姓名 -->
        <view class="form-item" v-if="false">
          <view class="form-label">户名<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写银行户名"
              v-model="cardInfo.cardName"
              @input="markTouched('touchedCardName')"
          />
        </view>
        <!-- 以下字段在上传结算卡照片并解析后显示 -->
        <view class="form-item" v-if="showSettleFields">
          <view class="form-label">银行卡号<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写银行卡号"
              v-model="cardInfo.cardNo"
              type="number"
          />
        </view>
        <view class="form-item" v-if="showSettleFields" @click="showBankRegionPicker = true">
          <view class="form-label">开户地<text style="color: #ee0a24;">*</text></view>
          <view class="picker">
            <text :style="{ color: bankRegionText ? '#333' : '#999' }">{{ bankRegionText || "请选择银行开户地" }}</text>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <view class="form-item" v-if="showSettleFields" @click="showBankPicker = true">
          <view class="form-label">选择银行<text style="color: #ee0a24;">*</text></view>
          <view class="picker">
            <text :style="{ color: bankText ? '#333' : '#999' }">{{ bankText || "请选择银行" }}</text>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <!-- 【已隐藏】持卡人证件类型 - 默认=00（身份证） -->
        <view class="form-item" v-if="false">
          <view class="form-label">持卡人证件类型<text style="color: #ee0a24;">*</text></view>
          <picker mode="selector" :range="certTypeOptions" :range-key="'text'" @change="onCertTypeChange">
            <view class="picker">
              <text>{{ certTypeText || "请选择证件类型" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <!-- 【已隐藏】持卡人证件号码 - 自动=身份证号 -->
        <view class="form-item" v-if="false">
          <view class="form-label">持卡人证件号码<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="自动填充身份证号码"
              v-model="cardInfo.certNo"
              @input="markTouched('touchedCardCertNo')"
              disabled
          />
        </view>
        <!-- 【已隐藏】证件有效期类型 - 自动=身份证有效期类型 -->
        <view class="form-item" v-if="false">
          <view class="form-label">证件有效期类型<text style="color: #ee0a24;">*</text></view>
          <picker mode="selector" :range="certValidityOptions" :range-key="'text'" @change="onCertValidityChange">
            <view class="picker">
              <text>{{ certValidityText || "请选择有效期类型" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <!-- 【已隐藏】证件有效期开始 - 自动=身份证有效期开始 -->
        <view class="form-item" v-if="false">
          <view class="form-label">证件有效期开始<text style="color: #ee0a24;">*</text></view>
          <picker mode="date" @change="onCardCertBeginDateChange" :value="cardInfo.certBeginDate">
            <view class="picker">
              <text :style="{ color: cardInfo.certBeginDate ? '#333' : '#999' }">{{ cardInfo.certBeginDate || "请选择开始日期" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <!-- 【已隐藏】证件有效期截止 - 自动=身份证有效期截止 -->
        <view class="form-item" v-if="false">
          <view class="form-label">证件有效期截止</view>
          <picker mode="date" @change="onCardCertEndDateChange" :value="cardInfo.certEndDate">
            <view class="picker">
              <text :style="{ color: cardInfo.certEndDate ? '#333' : '#999' }">{{ cardInfo.certEndDate || "请选择截止日期" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <!-- 【已隐藏】持卡人手机号 - 自动=手机号 -->
        <view class="form-item" v-if="false">
          <view class="form-label">持卡人手机号</view>
          <input
              class="form-input"
              placeholder="请填写持卡人手机号"
              v-model="cardInfo.mp"
              @input="markTouched('touchedCardMp')"
              type="number"
          />
        </view>
        <view class="field-hint" v-if="false">银行预留手机号</view>

        <!-- 取现类型（从结算与取现配置移入） -->
        <view class="form-item" v-if="showSettleFields">
          <view class="form-label">
            <text>取现类型</text>
            <text style="color: #ee0a24;">*</text>
          </view>
          <picker mode="selector" :range="cashTypeOptions" :range-key="'text'" @change="onCashTypeChange">
            <view class="picker">
              <text :style="{ color: cashTypeText ? '#333' : '#999' }">{{ cashTypeText || '请选择取现类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
      </view>
      </view>
      <!-- 经营信息 - 结算账户信息填完后显示 -->
      <view v-if="showBusinessSection">
      <view class="section-title">经营信息</view>

      <view class="section">
        <!-- 【已隐藏】商户名称 - 自动=身份证姓名 -->
        <view class="form-item" v-if="false">
          <view class="form-label">商户名称<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写商户名称"
              v-model="regName"
              @input="markTouched('touchedRegName')"
          />
        </view>

        <view class="form-item">
          <view class="form-label">商户简称</view>
          <input
              class="form-input"
              placeholder="请填写商户简称"
              v-model="shortName"
              @input="markTouched('touchedShortName')"
          />
        </view>
        <view class="field-hint">会展示在消费账单上</view>

        <!-- 手机号（从个人信息移入） -->
        <view class="form-item">
          <view class="form-label">手机号<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写法人实名手机号"
              v-model="contactMobileNo"
              @input="markTouchedAndForceSync('touchedContactMobileNo')"
              type="number"
          />
        </view>

        <!-- 电子邮箱（从个人信息移入） -->
        <view class="form-item">
          <view class="form-label">电子邮箱<text style="color: #ee0a24;">*</text></view>
          <input
              class="form-input"
              placeholder="请填写电子邮箱"
              v-model="contactEmail"
          />
        </view>

        <view class="form-item" @click="showMccPicker = true">
          <view class="form-label">所属行业(MCC)<text style="color: #ee0a24;">*</text></view>
          <view class="picker picker-mcc">
            <view class="mcc-text-wrapper">
              <text class="mcc-text" :class="{ 'mcc-scroll': isTextLong(mccText, 15) }" :style="{ color: mccText ? '#333' : '#999' }">{{ mccText || "请选择所属行业" }}</text>
            </view>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <view class="field-hint" v-if="mcc">{{ mcc }}</view>
        <!-- 微信支付宝类目 -->
        <view class="form-item" @click="showWxAipayMccPicker = true">
          <view class="form-label">微信支付宝类目<text style="color: #ee0a24;">*</text></view>
          <view class="picker picker-mcc">
            <view class="mcc-text-wrapper">
              <text class="mcc-text" :class="{ 'mcc-scroll': isTextLong(wxAipayMccText, 15) }" :style="{ color: wxAipayMccText ? '#333' : '#999' }">{{ wxAipayMccText || "请选择微信支付宝类目" }}</text>
            </view>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <view class="field-hint" v-if="wxAipayMcc">{{ wxAipayMcc }}</view>
        <!-- 银联银行卡类目 -->
        <view class="form-item" @click="showYlMccPicker = true">
          <view class="form-label">银联银行卡类目<text style="color: #ee0a24;">*</text></view>
          <view class="picker picker-mcc">
            <view class="mcc-text-wrapper">
              <text class="mcc-text" :class="{ 'mcc-scroll': isTextLong(ylMccText, 15) }" :style="{ color: ylMccText ? '#333' : '#999' }">{{ ylMccText || "请选择银联银行卡类目" }}</text>
            </view>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <view class="field-hint" v-if="ylMcc">{{ ylMcc }}</view>
        <!-- 【已隐藏】场景类型 - 默认=OFFLINE（线下） -->
        <view class="form-item" v-if="false">
          <view class="form-label">场景类型<text style="color: #ee0a24;">*</text></view>
          <picker mode="selector" :range="sceneTypeOptions" :range-key="'text'" @change="onSceneTypeChange">
            <view class="picker">
              <text :style="{ color: sceneTypeText ? '#333' : '#999' }">{{ sceneTypeText || "请选择场景类型" }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        <!-- 经营区 - 用户选择，保留 -->
        <view class="form-item" @click="showRegionPicker = true">
          <view class="form-label">经营区<text style="color: #ee0a24;">*</text></view>
          <view class="picker">
            <text :style="{ color: regionText ? '#333' : '#999' }">{{ regionText || "请选择经营区" }}</text>
            <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
          </view>
        </view>
        <!-- 【已隐藏】经营详细地址 - 自动=身份证地址 -->
        <view class="form-item" v-if="false">
          <view class="form-label">
            经营详细地址
            <text v-if="sceneType === 'OFFLINE' || sceneType === 'ALL'" style="color: #ee0a24;">*</text>
          </view>
          <input
              class="form-input"
              placeholder="请填写经营详细地址"
              v-model="detailAddr"
              @input="markTouched('touchedDetailAddr')"
          />
        </view>
        <view class="field-hint" v-if="false">
          <text v-if="sceneType === 'ONLINE'">线上场景选填</text>
          <text v-else>线下场景必填</text>
        </view>
      </view>
      </view>

      <!-- 结算与取现配置 - 【已隐藏】取现类型已移到结算账户信息 -->
      <view v-if="false">
      <view class="section-title">结算与取现配置</view>
      <view class="section">
        <!-- 结算周期 - 已注释，恢复时取消注释即可
        <view class="form-item">
          <view class="form-label">
            <text>结算周期</text>
            <text style="color: #ee0a24;">*</text>
          </view>
          <picker mode="selector" :range="settleCycleOptions" :range-key="'text'" @change="onSettleCycleChange">
            <view class="picker">
              <text :style="{ color: settleCycleText ? '#333' : '#999' }">{{ settleCycleText || '请选择结算周期' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
        -->
        <!-- 取现类型 -->
        <view class="form-item">
          <view class="form-label">
            <text>取现类型</text>
            <text style="color: #ee0a24;">*</text>
          </view>
          <picker mode="selector" :range="cashTypeOptions" :range-key="'text'" @change="onCashTypeChange">
            <view class="picker">
              <text :style="{ color: cashTypeText ? '#333' : '#999' }">{{ cashTypeText || '请选择取现类型' }}</text>
              <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
            </view>
          </picker>
        </view>
      </view>
      </view>

      <!-- 店铺照片 - 经营信息填完后显示 (仅线下场景) -->
      <view v-if="showStoreSection && (sceneType === 'OFFLINE' || sceneType === 'ALL')">
        <view class="section-title">店铺照片</view>

        <view class="section">
          <!-- 店铺门头照 -->
          <view class="form-item">
            <view class="form-label">店铺门头照<text style="color: #ee0a24;">*</text></view>
            <view class="photo-upload">
              <view class="upload-item single">
                <view class="upload-box" @click="uploadStoreHeaderPic">
                  <image
                      v-if="storeHeaderPic"
                      :src="storeHeaderPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="storeHeaderPic"
                      class="delete-icon"
                      @click.stop="deleteImage('storeHeader')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">店铺门头照</text>
                    <text class="upload-tip">点击拍照上传</text>
                  </view>
                </view>
              </view>
            </view>
          </view>

          <!-- 店铺内景照 -->
          <view class="form-item">
            <view class="form-label">店铺内景照<text style="color: #ee0a24;">*</text></view>
            <view class="photo-upload">
              <view class="upload-item single">
                <view class="upload-box" @click="uploadStoreIndoorPic">
                  <image
                      v-if="storeIndoorPic"
                      :src="storeIndoorPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="storeIndoorPic"
                      class="delete-icon"
                      @click.stop="deleteImage('storeIndoor')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">店铺内景照</text>
                    <text class="upload-tip">点击拍照上传</text>
                  </view>
                </view>
              </view>
            </view>
          </view>

          <!-- 收银台照片 -->
          <view class="form-item">
            <view class="form-label">收银台照片<text style="color: #ee0a24;">*</text></view>
            <view class="photo-upload">
              <view class="upload-item single">
                <view class="upload-box" @click="uploadStoreCashierDeskPic">
                  <image
                      v-if="storeCashierDeskPic"
                      :src="storeCashierDeskPic"
                      class="id-card-image"
                      mode="aspectFill"
                  ></image>
                  <view
                      v-if="storeCashierDeskPic"
                      class="delete-icon"
                      @click.stop="deleteImage('storeCashier')"
                  >
                    <uni-icons type="clear" size="14" color="#fff"></uni-icons>
                  </view>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="camera" size="36"></uni-icons>
                    <text class="upload-text">收银台照片</text>
                    <text class="upload-tip">点击拍照上传</text>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 其他信息 - 【已隐藏】整个区块 -->
      <view v-if="false">
        <view class="section-title">其他信息</view>

        <view class="section">
          <!-- 【已隐藏】管理员账号 - 不必填 -->
          <view class="form-item">
            <view class="form-label">管理员账号</view>
            <input
                class="form-input"
                placeholder="用于商户平台登录"
                v-model="loginName"
            />
          </view>
          <view class="field-hint">支持英文、数字、下划线，长度4-32位</view>

          <!-- 【已隐藏】商户通知方式 -->
          <view class="form-item">
            <view class="form-label">商户通知方式</view>
            <picker mode="selector" :range="smsSendFlagOptions" :range-key="'text'" @change="onSmsSendFlagChange">
              <view class="picker">
                <text :style="{ color: smsSendFlagText ? '#333' : '#999' }">{{ smsSendFlagText || "请选择通知方式" }}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>

          <!-- 【已隐藏】商户主页URL -->
          <view class="form-item">
            <view class="form-label">商户主页URL</view>
            <input
                class="form-input"
                placeholder="https://example.com"
                v-model="merUrl"
            />
          </view>

          <!-- 【已隐藏】备注 -->
          <view class="form-item" style="display: block; align-items: flex-start;">
            <view class="form-label">备注</view>
            <textarea
                class="textarea-input"
                placeholder="请输入备注信息（可选）"
                v-model="remarks"
                maxlength="300"
            />
          </view>
        </view>
      </view>
    </scroll-view>

    <!-- 底部按钮 -->
    <view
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
    <u-popup v-model="showErrorModal" mode="center" border-radius="20" width="600rpx">
      <view class="error-modal">
        <view class="error-modal-title">{{ errorModalTitle }}</view>
        <view class="error-modal-content">
          <view class="error-item" v-for="(item, index) in errorModalList" :key="index">
            <text class="error-index">{{ index + 1 }}.</text>
            <text class="error-text">{{ item }}</text>
          </view>
        </view>
        <view class="error-modal-footer">
          <button class="error-modal-btn" @click="showErrorModal = false">我知道了</button>
        </view>
      </view>
    </u-popup>

    <!-- MCC选择器弹框 -->
    <u-popup v-model="showMccPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="showMccPicker = false">取消</text>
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
    </u-popup>

    <!-- 微信支付宝类目选择器弹框 -->
    <u-popup v-model="showWxAipayMccPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="showWxAipayMccPicker = false">取消</text>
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
    </u-popup>

    <!-- 银联银行卡类目选择器弹框 -->
    <u-popup v-model="showYlMccPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="showYlMccPicker = false">取消</text>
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
    </u-popup>

    <!-- 地区选择器弹框 -->
    <u-popup v-model="showRegionPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="showRegionPicker = false">取消</text>
          <text class="picker-title">选择经营地区</text>
          <text class="picker-confirm" @click="confirmRegion">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="regionSearchKeyword" placeholder="搜索省市区" @change="searchRegion" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <!-- 搜索结果显示 -->
          <view v-if="regionSearchKeyword" class="region-search-list">
            <view
              v-for="(item, index) in filteredRegionList"
              :key="index"
              class="region-search-item"
              @click="selectRegionFromSearch(item)"
            >
              <text>{{ item.fullPath }}</text>
            </view>
            <view v-if="filteredRegionList.length === 0" class="empty-tip">
              <text>未找到匹配的地区</text>
            </view>
          </view>
          <!-- 级联选择显示 -->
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
              <!-- 省份列表 -->
              <view v-if="regionLevel === 0" class="region-items">
                <view
                  v-for="(item, key) in regionData"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegion.province === key }"
                  @click="selectProvince(key, item)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegion.province === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <!-- 城市列表 -->
              <view v-if="regionLevel === 1 && currentProvinceData" class="region-items">
                <view
                  v-for="(item, key) in currentProvinceData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempRegion.city === key }"
                  @click="selectCity(key, item)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempRegion.city === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <!-- 区县列表 -->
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
    </u-popup>

    <!-- 银行省市级联选择弹窗 -->
    <u-popup v-model="showBankRegionPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="cancelBankRegion">取消</text>
          <text class="picker-title">选择开户地</text>
          <text class="picker-confirm" @click="confirmBankRegion">确定</text>
        </view>
        <view class="picker-search">
          <u-search v-model="bankRegionSearchKeyword" placeholder="搜索省市" @change="searchBankRegion" :show-action="false" shape="square"></u-search>
        </view>
        <scroll-view scroll-y class="picker-content">
          <!-- 搜索结果显示 -->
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
          <!-- 级联选择显示 -->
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
              <!-- 省份列表 -->
              <view v-if="bankRegionLevel === 0" class="region-items">
                <view
                  v-for="(item, key) in regionData"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempBankRegion.province === key }"
                  @click="selectBankProvince(key, item)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempBankRegion.province === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
              <!-- 城市列表 -->
              <view v-if="bankRegionLevel === 1 && currentBankProvinceData" class="region-items">
                <view
                  v-for="(item, key) in currentBankProvinceData.items"
                  :key="key"
                  class="region-item"
                  :class="{ 'active': tempBankRegion.city === key }"
                  @click="selectBankCity(key, item)"
                >
                  <text>{{ key }}</text>
                  <uni-icons v-if="tempBankRegion.city === key" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>
    </u-popup>

    <!-- 银行选择弹窗 -->
    <u-popup v-model="showBankPicker" mode="bottom" border-radius="20" :safe-area-inset-bottom="true">
      <view class="picker-popup">
        <view class="picker-header">
          <text class="picker-cancel" @click="showBankPicker = false">取消</text>
          <text class="picker-title">选择银行</text>
          <text class="picker-confirm" @click="confirmBank">确定</text>
        </view>

        <view class="picker-search">
          <u-search v-model="bankSearchKeyword" placeholder="搜索银行名称或代码" @change="searchBank" :show-action="false" shape="square"></u-search>
        </view>

        <scroll-view scroll-y class="picker-content">
          <view class="bank-list">
            <view v-if="filteredBankList.length === 0" class="empty-result">
              <text>未找到相关银行</text>
            </view>
            <view v-for="(item, index) in filteredBankList" :key="index"
                  class="bank-item" :class="{ 'active': tempBankCode === item.code }"
                  @click="selectBank(item)">
              <view class="bank-item-content">
                <view class="bank-name">{{ item.name }}</view>
                <view class="bank-code">{{ item.code }}</view>
              </view>
              <uni-icons v-if="tempBankCode === item.code" type="checkmarkempty" size="20" color="#017afe"></uni-icons>
            </view>
          </view>
        </scroll-view>
      </view>
    </u-popup>
  </view>
</template>

<script>
import baseURL from "@/utils/BaseUrl.js";
import { validateIdCard, validatePhone } from "@/utils/validate.js";
import { safeApiCall, handle401Error } from "@/utils/auth.js";
import { imageUtil } from '@/utils/imageUtil';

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
  data() {
    return {
      isEdit: false,        // 是否为编辑模式（补件/修改）
      huifuId: '',          // 汇付ID（编辑模式时使用）
      // 错误提示弹窗
      showErrorModal: false,
      errorModalTitle: '',
      errorModalList: [],
      // 弹框控制
      showMccPicker: false,
      showWxAipayMccPicker: false,
      showYlMccPicker: false,
      showRegionPicker: false,
      showBankRegionPicker: false,
      showBankPicker: false,

      // MCC相关
      mccData: [],
      mccSearchKeyword: '',
      filteredMccList: [],
      tempMcc: '',
      mccText: '',

      // 微信支付宝类目相关
      wxAipayMccData: [],
      wxAipayMccSearchKeyword: '',
      filteredWxAipayMccList: [],
      tempWxAipayMcc: '',
      wxAipayMccText: '',
      wxAipayMcc: '',

      // 银联银行卡类目相关
      ylMccData: [],
      ylMccSearchKeyword: '',
      filteredYlMccList: [],
      tempYlMcc: '',
      ylMccText: '',
      ylMcc: '',

      // 地区相关
      regionData: {},
      regionSearchKeyword: '',
      filteredRegionList: [],
      regionLevel: 0, // 0=省份, 1=城市, 2=区县
      tempRegion: {
        province: '',
        provinceCode: '',
        city: '',
        cityCode: '',
        district: '',
        districtCode: ''
      },
      regionText: '',
      currentProvinceData: null,
      currentCityData: null,

      // 银行省市相关
      bankRegionSearchKeyword: '',
      filteredBankRegionList: [],
      bankRegionLevel: 0, // 0=省份, 1=城市
      tempBankRegion: {
        province: '',
        provinceCode: '',
        city: '',
        cityCode: ''
      },
      bankRegionText: '',
      currentBankProvinceData: null,

      // 银行相关
      bankList: [
        { code: '01040000', name: '中国银行' },
        { code: '01030000', name: '中国农业银行' },
        { code: '01020000', name: '中国工商银行' },
        { code: '01050000', name: '中国建设银行' },
        { code: '03010000', name: '交通银行' },
        { code: '04030000', name: '中国邮政储蓄银行' },
        { code: '03040000', name: '华夏银行' },
        { code: '03080000', name: '招商银行' },
        { code: '03100000', name: '上海浦东发展银行' },
        { code: '03160000', name: '浙商银行' },
        { code: '03060000', name: '广发银行' },
        { code: '03130012', name: '天津银行' },
        { code: '31346100', name: '济宁银行' },
        { code: '03050000', name: '中国民生银行' }
      ],
      bankSearchKeyword: '',
      filteredBankList: [],
      tempBankCode: '',
      bankText: '',

      // 身份证信息
      legalCertFrontPic: "", // 身份证人像面
      legalCertBackPic: "", // 身份证国徽面

      statusBarHeight: 0,
      navBarHeight: 44,
      isIPhoneX: false,
      currentStep: 1,
      progressSteps: ["基本信息", "身份证信息", "结算账户", "其他信息"],
      isSubmitting: false,

      // ========== 渐进式表单状态 ==========
      showIdCardFields: false,      // 身份证其他字段是否显示（上传图片解析后=true）
      showSettleSection: false,     // 结算账户模块是否显示（身份证填完后=true）
      showSettleFields: false,      // 结算账户其他字段是否显示（上传结算卡解析后=true）
      showBusinessSection: false,   // 经营信息模块是否显示（结算账户填完后=true）
      showStoreSection: false,      // 店铺照片模块是否显示（经营信息填完后=true）

      // 表单数据
      realName: "",
      idCardNumber: "",
      idAge: "",
      contactMobileNo: "",
      contactEmail: "",
      regName: "",
      mcc: "",
      region: [],
      legalAddr: "",
      legalCertBeginDate: "",
      legalCertEndDate: "",
      cardInfo: {
        cardType: "0",  // 结算类型：0=对私
        cardName: "",
        cardNo: "",
        areaId: "",
        provId: "", // 新增：银行所在省
        bankCode: "",
        certType: "00", // 默认身份证
        certNo: "",
        certValidityType: "0", // 默认非长期有效
        certBeginDate: "",
        certEndDate: "",
        mp: "", // 新增：持卡人手机号
      },
      settleCardFrontPic: "",
      sceneType: "", // 场景类型
      sceneTypeText: "",
      certTypeText: "身份证",
      certValidityText: "非长期有效",

      // 新增字段
      shortName: "",
      detailAddr: "",
      occupation: "1D",                 // 负责人职业，默认1D（商业工作人员）
      legalCertType: "00",            // 法人证件类型，默认身份证
      legalCertValidityType: "0",
      loginName: "",                    // 管理员账号，隐藏字段不传
      smsSendFlag: "M",                 // 通知标识，默认M（短信）
      merUrl: "",                       // 商户主页URL，隐藏字段不传
      remarks: "",

      // ========== 费率配置（从后端动态获取） ==========
      feeRateConfig: {
        settle: {},  // 结算费率，页面加载时从后端获取
        cash: {}     // 取现费率，页面加载时从后端获取
      },

      // ========== 结算配置 ==========
      settleConfig: {
        settle_cycle: "D1",
        settle_pattern: "P0",
        settle_batch_no: "100",
        out_settle_flag: "2",
        is_priority_receipt: "N",
        fixed_ratio: "0.05",
        constant_amt: "0.00",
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

      // 店铺照片（线下场景）
      storeHeaderPic: "", // 店铺门头照
      storeIndoorPic: "", // 店铺内景照
      storeCashierDeskPic: "", // 收银台照片

      // 选项数据
      sceneTypeOptions: [
        { text: "线上场景", value: "ONLINE" },
        { text: "线下场景", value: "OFFLINE" },
        { text: "线上线下", value: "ALL" },
      ],
      certTypeOptions: [
        { text: "身份证", value: "00" },
        { text: "护照", value: "01" },
        { text: "军官证", value: "02" },
        { text: "士兵证", value: "03" },
        { text: "回乡证", value: "04" },
        { text: "户口本", value: "05" },
        { text: "外国护照", value: "06" },
        { text: "其他", value: "07" },
        { text: "暂住证", value: "08" },
        { text: "警官证", value: "09" },
        { text: "文职干部证", value: "10" },
        { text: "港澳台同胞通行证", value: "11" },
        { text: "外国人居留证", value: "13" },
        { text: "台胞证", value: "14" },
        { text: "港澳台居住证", value: "15" }
      ],
      certValidityOptions: [
        { text: "长期有效", value: "1" },
        { text: "非长期有效", value: "0" },
      ],
      occupationOptions: [
        { value: "1A", text: "专业技术人员" },
        { value: "1B", text: "国家机关/党群组织/企事业单位负责人" },
        { value: "1C", text: "办事人员和有关人员" },
        { value: "1D", text: "商业工作人员" },
        { value: "1E", text: "服务性工作人员" },
        { value: "1F", text: "农林牧渔劳动者" },
        { value: "1G", text: "生产工人/运输工人和有关人员" },
        { value: "1H", text: "军人" },
      ],
      legalCertValidityOptions: [
        { value: "0", text: "非长期有效" },
        { value: "1", text: "长期有效" },
      ],
      smsSendFlagOptions: [
        { value: "M", text: "短信通知" },
        { value: "E", text: "邮件通知" },
        { value: "A", text: "短信+邮件" },
        { value: "", text: "不通知" },
      ],

      // 显示文本
      occupationText: "",
      legalCertValidityText: "非长期有效",
      smsSendFlagText: "",

      // 待处理的编码（用于编辑模式，等数据加载后设置显示文本）
      pendingRegionCodes: null,      // { provId, areaId, districtId }
      pendingBankRegionCodes: null,  // { provId, areaId }
      pendingMcc: null,              // MCC编码
      pendingWxAipayMcc: null,       // 微信支付宝MCC编码
      pendingYlMcc: null,            // 银联MCC编码

      // 手动修改标记（用于编辑模式自动赋值保护）
      touchedRealName: false,
      touchedIdCardNumber: false,
      touchedLegalAddr: false,
      touchedLegalCertBeginDate: false,
      touchedLegalCertEndDate: false,
      touchedLegalCertValidityType: false,
      touchedContactMobileNo: false,
      touchedRegName: false,
      touchedShortName: false,
      touchedDetailAddr: false,
      touchedCardName: false,
      touchedCardCertNo: false,
      touchedCardCertBegin: false,
      touchedCardCertEnd: false,
      touchedCardCertValidity: false,
      touchedCardMp: false,
    };
  },
  computed: {
    // ========== 渐进式表单 - 模块完成状态判断 ==========
    // 身份证信息是否完成
    isIdCardCompleted() {
      return !!(this.legalCertFrontPic && this.legalCertBackPic &&
             this.realName && this.idCardNumber && this.legalAddr &&
             this.legalCertBeginDate &&
             (this.legalCertValidityType === '1' || this.legalCertEndDate));
    },
    // 结算账户信息是否完成
    isSettleCompleted() {
      return !!(this.settleCardFrontPic &&
             this.cardInfo.cardNo && this.bankRegionText && this.bankText &&
             this.cashConfig.cash_type);
    },
    // 经营信息是否完成
    isBusinessCompleted() {
      return !!(this.contactMobileNo && this.contactEmail &&
             this.mcc && this.wxAipayMcc && this.ylMcc && this.regionText);
    },
  },
  onLoad(options) {
    this.checkIPhoneX();
    this.initNavBar();
    this.initFormData();
    // 初始化银行列表
    this.filteredBankList = this.bankList;
    // 加载MCC和地区数据
    this.loadMccData();
    this.loadWxAipayMccData();  // 新增：加载微信支付宝MCC数据
    this.loadYlMccData();       // 新增：加载银联MCC数据
    this.loadRegionData();
    // 加载费率配置
    this.loadFeeRateConfig();

    // ========== 设置默认值 ==========
    // 场景类型默认线下
    this.sceneType = 'OFFLINE';
    this.sceneTypeText = '线下场景';
    // MCC 默认值
    this.mcc = '5651';
    this.wxAipayMcc = '5699';
    this.ylMcc = '5699';
    // MCC 显示文本会在数据加载后自动设置

    if (options && options.type) {
      this.selectedType = options.type;
    }
    // 检查是否为编辑模式
    if (options && options.edit === 'true') {
      this.isEdit = true;
      // 编辑模式下也加载微信支付宝和银联MCC数据
      this.loadWxAipayMccData();
      this.loadYlMccData();
      this.getMerchant();
    }
  },
  watch: {
    // ========== 渐进式表单 - 自动显示下一模块 ==========
    isIdCardCompleted(val) {
      if (val && !this.showSettleSection) {
        this.showSettleSection = true;
        console.log('[渐进式表单] 身份证信息完成，显示结算账户模块');
      }
    },
    isSettleCompleted(val) {
      if (val && !this.showBusinessSection) {
        this.showBusinessSection = true;
        console.log('[渐进式表单] 结算账户信息完成，显示经营信息模块');
      }
    },
    isBusinessCompleted(val) {
      if (val && !this.showStoreSection) {
        this.showStoreSection = true;
        console.log('[渐进式表单] 经营信息完成，显示店铺照片模块');
      }
    },
    // ========== 自动赋值逻辑（仅目标字段为空时赋值，避免编辑模式覆盖）==========
    // 身份证姓名 → 户名、商户名称
    realName(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // 身份证地址 → 经营详细地址
    legalAddr(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // 身份证有效期类型 → 持卡人证件有效期类型
    legalCertValidityType(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
      // 同步更新显示文本
      if (newVal === '0') {
        this.certValidityText = '非长期有效';
      } else if (newVal === '1') {
        this.certValidityText = '长期有效';
      }
    },
    // 身份证有效期开始 → 持卡人证件有效期开始
    legalCertBeginDate(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // 身份证有效期截止 → 持卡人证件有效期截止
    legalCertEndDate(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // 手机号 → 持卡人手机号
    contactMobileNo(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }
    },
    // ========== 原有逻辑 ==========
    // 监听身份证号码变化，自动更新持卡人证件号码和计算年龄
    idCardNumber(newVal) {
      if (newVal) {
        this.syncDerivedFields();
      }

      // 自动计算年龄
      if (newVal && newVal.length === 18) {
        const birthYear = newVal.substring(6, 10);
        const birthMonth = newVal.substring(10, 12);
        const birthDay = newVal.substring(12, 14);

        const today = new Date();
        const birthDate = new Date(birthYear, parseInt(birthMonth) - 1, birthDay);

        let age = today.getFullYear() - birthDate.getFullYear();
        const monthDiff = today.getMonth() - birthDate.getMonth();

        // 如果还没到生日，年龄减1
        if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < birthDate.getDate())) {
          age--;
        }

        this.idAge = age;
      } else {
        this.idAge = '';
      }
    },
    // 监听微信支付宝类目弹窗打开，自动加载数据
    showWxAipayMccPicker(newVal) {
      if (newVal) {
        this.loadWxAipayMccData();
      }
    },
    // 监听银联银行卡类目弹窗打开，自动加载数据
    showYlMccPicker(newVal) {
      if (newVal) {
        this.loadYlMccData();
      }
    },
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
    }
  },
  methods: {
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
      if (this.realName) {
        if (force || (!this.touchedCardName && (this.touchedRealName || !this.cardInfo.cardName))) {
          this.cardInfo.cardName = this.realName;
        }
        if (force || (!this.touchedRegName && (this.touchedRealName || !this.regName))) {
          this.regName = this.realName;
        }
        if (force || (!this.touchedShortName && (this.touchedRealName || !this.shortName))) {
          this.shortName = this.realName;
        }
      }

      if (this.legalAddr && (force || (!this.touchedDetailAddr && (this.touchedLegalAddr || !this.detailAddr)))) {
        this.detailAddr = this.legalAddr;
      }

      if (this.legalCertValidityType && (force || (!this.touchedCardCertValidity &&
          (this.touchedLegalCertValidityType || !this.cardInfo.certValidityType)))) {
        this.cardInfo.certValidityType = this.legalCertValidityType;
      }

      if (this.legalCertBeginDate && (force || (!this.touchedCardCertBegin &&
          (this.touchedLegalCertBeginDate || !this.cardInfo.certBeginDate)))) {
        this.cardInfo.certBeginDate = this.legalCertBeginDate;
      }

      if (this.legalCertEndDate && (force || (!this.touchedCardCertEnd &&
          (this.touchedLegalCertEndDate || !this.cardInfo.certEndDate)))) {
        this.cardInfo.certEndDate = this.legalCertEndDate;
      }

      if (this.idCardNumber && (force || (!this.touchedCardCertNo &&
          (this.touchedIdCardNumber || !this.cardInfo.certNo)))) {
        this.cardInfo.certNo = this.idCardNumber;
      }

      if (this.contactMobileNo && (force || (!this.touchedCardMp &&
          (this.touchedContactMobileNo || !this.cardInfo.mp)))) {
        this.cardInfo.mp = this.contactMobileNo;
      }
    },
    // ========== 费率配置加载 ==========
    loadFeeRateConfig() {
      this.$get('/api/merchant/fee-rate-config', { merchantType: 'PERSONAL' }).then(res => {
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

    // ========== 数据加载方法 ==========
    // 获取商户信息（编辑模式时调用）
    getMerchant() {
      this.$get('/merchant/onboard/getMerchant?type=PERSONAL').then(res => {
        if (res.code === 200 && res.data) {
          const data = res.data;

          // 保存汇付ID
          if (data.huifuId) {
            this.huifuId = data.huifuId;
          }

          // 加载表单数据
          if (data.detail && data.detail.payload) {
            const payload = data.detail.payload;

            // 日期格式转换函数：20260102 -> 2026-01-02，202601 -> 2026-01
            const formatDateForDisplay = (dateStr) => {
              if (!dateStr) return '';
              // 8位日期：yyyyMMdd -> yyyy-MM-dd
              if (dateStr.length === 8) {
                return `${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}-${dateStr.substring(6, 8)}`;
              }
              // 6位日期：yyyyMM -> yyyy-MM
              if (dateStr.length === 6) {
                return `${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}`;
              }
              return dateStr;
            };

            // 基本信息
            this.regName = payload.regName || '';
            this.shortName = payload.shortName || '';
            this.realName = payload.regName || '';

            // MCC 类目
            this.mcc = payload.mcc || '';
            this.wxAipayMcc = payload.wxAipayMcc || '';
            this.ylMcc = payload.ylMcc || '';
            // 设置 MCC 显示文本（需要根据 mcc 值查找对应的名称）
            // 由于数据是异步加载的，先设置待处理标记
            if (this.mcc) {
              this.tempMcc = this.mcc;
              this.pendingMcc = this.mcc;
            }
            if (this.wxAipayMcc) {
              this.tempWxAipayMcc = this.wxAipayMcc;
              this.pendingWxAipayMcc = this.wxAipayMcc;
            }
            if (this.ylMcc) {
              this.tempYlMcc = this.ylMcc;
              this.pendingYlMcc = this.ylMcc;
            }
            // 尝试立即解析（如果数据已加载）
            this.resolvePendingMcc();
            this.resolvePendingWxAipayMcc();
            this.resolvePendingYlMcc();

            // 场景类型（隐藏字段，默认=OFFLINE）
            this.sceneType = payload.sceneType || 'OFFLINE';
            if (this.sceneType) {
              const sceneOption = this.sceneTypeOptions.find(opt => opt.value === this.sceneType);
              if (sceneOption) {
                this.sceneTypeText = sceneOption.text;
              }
            }

            // 身份证信息
            this.idCardNumber = payload.legalCertNo || '';
            this.legalCertType = payload.legalCertType || '00';
            this.legalAddr = payload.legalAddr || '';
            this.legalCertBeginDate = formatDateForDisplay(payload.legalCertBeginDate);
            this.legalCertEndDate = formatDateForDisplay(payload.legalCertEndDate);
            this.legalCertValidityType = payload.legalCertValidityType || '0';
            // 设置有效期类型文本
            if (this.legalCertValidityType === '1') {
              this.legalCertValidityText = '长期有效';
            } else {
              this.legalCertValidityText = '非长期有效';
            }

            // 负责人职业
            this.occupation = payload.occupation || '';
            if (this.occupation) {
              const occupationOption = this.occupationOptions.find(opt => opt.value === this.occupation);
              if (occupationOption) {
                this.occupationText = occupationOption.text;
              }
            }

            // 联系信息
            this.contactMobileNo = payload.contactMobileNo || '';
            this.contactEmail = payload.contactEmail || '';
            // 隐藏字段：管理员账号，默认=联系人手机号
            this.loginName = payload.loginName || payload.contactMobileNo || '';

            // 经营地址（隐藏字段，默认=身份证地址）
            this.detailAddr = payload.detailAddr || payload.legalAddr || '';
            // 设置地区信息
            if (payload.provId && payload.areaId && payload.districtId) {
              this.tempRegion.provinceCode = payload.provId;
              this.tempRegion.cityCode = payload.areaId;
              this.tempRegion.districtCode = payload.districtId;
              // 需要根据地区编码查找地区名称并设置 regionText
              // 这个需要在地区数据加载完成后处理
              this.pendingRegionCodes = {
                provId: payload.provId,
                areaId: payload.areaId,
                districtId: payload.districtId
              };
              // 尝试立即解析（如果数据已加载）
              this.resolvePendingRegionCodes();
            }

            // 银行卡信息
            if (payload.cardInfo) {
              const cardInfo = typeof payload.cardInfo === 'string'
                ? JSON.parse(payload.cardInfo)
                : payload.cardInfo;
              this.cardInfo = {
                ...this.cardInfo,
                cardType: cardInfo.cardType || '0',
                // 隐藏字段：户名，默认=身份证姓名
                cardName: cardInfo.cardName || payload.regName || '',
                cardNo: cardInfo.cardNo || '',
                provId: cardInfo.provId || '',
                areaId: cardInfo.areaId || '',
                bankCode: cardInfo.bankCode || '',
                // 隐藏字段：持卡人证件类型，默认=00（身份证）
                certType: cardInfo.certType || '00',
                // 隐藏字段：持卡人证件号，默认=身份证号
                certNo: cardInfo.certNo || payload.legalCertNo || '',
                // 隐藏字段：证件有效期类型，默认=身份证有效期类型
                certValidityType: cardInfo.certValidityType || payload.legalCertValidityType || '0',
                // 隐藏字段：证件有效期开始，默认=身份证有效期开始
                certBeginDate: formatDateForDisplay(cardInfo.certBeginDate || payload.legalCertBeginDate),
                // 隐藏字段：证件有效期截止，默认=身份证有效期截止
                certEndDate: formatDateForDisplay(cardInfo.certEndDate || payload.legalCertEndDate),
                // 隐藏字段：持卡人手机号，默认=联系人手机号
                mp: cardInfo.mp || payload.contactMobileNo || ''
              };
              // 设置银行选择文本
              if (cardInfo.bankCode) {
                const bankOption = this.bankList.find(b => b.code === cardInfo.bankCode);
                if (bankOption) {
                  this.bankText = bankOption.name;
                  this.tempBankCode = cardInfo.bankCode;
                }
              }
              // 设置开户地区（需要在地区数据加载后处理）
              if (cardInfo.provId && cardInfo.areaId) {
                this.pendingBankRegionCodes = {
                  provId: cardInfo.provId,
                  areaId: cardInfo.areaId
                };
                // 尝试立即解析（如果数据已加载）
                this.resolvePendingRegionCodes();
              }
              // 设置持卡人证件有效期类型文本
              if (cardInfo.certValidityType === '1') {
                this.certValidityText = '长期有效';
              } else {
                this.certValidityText = '非长期有效';
              }
            }

            // 商户通知方式
            this.smsSendFlag = payload.smsSendFlag || '';
            if (this.smsSendFlag) {
              const smsOption = this.smsSendFlagOptions?.find(opt => opt.value === this.smsSendFlag);
              if (smsOption) {
                this.smsSendFlagText = smsOption.text;
              }
            }

            // 商户主页URL
            this.merUrl = payload.merUrl || '';

            // 备注
            this.remarks = payload.remarks || '';

            // 结算配置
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

            // 取现配置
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
            this.legalCertFrontPic = payload.legalCertFrontPic || '';
            this.legalCertBackPic = payload.legalCertBackPic || '';
            this.settleCardFrontPic = payload.settleCardFrontPic || '';
            this.storeHeaderPic = payload.storeHeaderPic || '';
            this.storeIndoorPic = payload.storeIndoorPic || '';
            this.storeCashierDeskPic = payload.storeCashierDeskPic || '';

            // 编辑模式：补齐自动赋值字段（与新增一致）
            this.syncDerivedFields();

            // 编辑模式：显示所有模块和字段
            this.showIdCardFields = true;
            this.showSettleSection = true;
            this.showSettleFields = true;
            this.showBusinessSection = true;
            this.showStoreSection = true;
            console.log('[渐进式表单] 编辑模式，显示所有模块');
          }
        }
      }).catch(err => {
        console.error('[getMerchant] 获取商户数据失败:', err);
        uni.showToast({
          title: '加载数据失败',
          icon: 'none'
        });
      });
    },
    loadMccData() {
      if (this.mccData.length > 0) {
        // 数据已加载，检查是否有待处理的MCC
        this.resolvePendingMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.mccData = res.data;
            this.filteredMccList = [...this.mccData];
            // 检查是否有待处理的MCC编码
            this.resolvePendingMcc();
          } else {
            console.error('加载MCC数据失败，状态码:', res.statusCode);
          }
          uni.hideLoading();
        },
        fail: (err) => {
          console.error('网络请求失败:', err);
        }
      });
    },

    // 加载微信支付宝类目数据
    loadWxAipayMccData() {
      if (this.wxAipayMccData.length > 0) {
        // 数据已加载，检查是否有待处理的MCC
        this.resolvePendingWxAipayMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/wx-zfb-mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.wxAipayMccData = res.data;
            this.filteredWxAipayMccList = [...res.data];
            // 检查是否有待处理的MCC编码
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
      if (this.ylMccData.length > 0) {
        // 数据已加载，检查是否有待处理的MCC
        this.resolvePendingYlMcc();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/yl-mcc.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.ylMccData = res.data;
            this.filteredYlMccList = [...res.data];
            // 检查是否有待处理的MCC编码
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

    loadRegionData() {
      if (Object.keys(this.regionData).length > 0) {
        // 数据已加载，检查是否有待处理的地区编码
        this.resolvePendingRegionCodes();
        return;
      }
      uni.request({
        url: `${STATIC_DATA_BASE}/region.json`,
        method: 'GET',
        success: (res) => {
          if (res.statusCode === 200) {
            this.regionData = res.data;
            // 检查是否有待处理的地区编码
            this.resolvePendingRegionCodes();
          } else {
            console.error('加载地区数据失败，状态码:', res.statusCode);
          }
          uni.hideLoading();
        },
        fail: (err) => {
          console.error('网络请求失败:', err);
        }
      });
    },

    // ========== 待处理编码解析方法 ==========
    // 根据编码查找地区名称
    findRegionNamesByCode(provId, areaId, districtId) {
      if (Object.keys(this.regionData).length === 0) return null;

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

    // 解析待处理的 MCC 编码
    resolvePendingMcc() {
      if (this.mccData.length === 0) return;

      // 如果有待处理的MCC，使用待处理的值
      const mccToResolve = this.pendingMcc || this.mcc;
      if (mccToResolve) {
        const selectedItem = this.mccData.find(item => item['HFMCC code'] === mccToResolve);
        if (selectedItem) {
          this.mccText = selectedItem['HFMCC名称'];
        }
      }
      this.pendingMcc = null;
    },

    // 解析待处理的微信支付宝 MCC 编码
    resolvePendingWxAipayMcc() {
      if (this.wxAipayMccData.length === 0) return;

      // 如果有待处理的MCC，使用待处理的值
      const mccToResolve = this.pendingWxAipayMcc || this.wxAipayMcc;
      if (mccToResolve) {
        const selectedItem = this.wxAipayMccData.find(item => item['MCC码'] === mccToResolve);
        if (selectedItem) {
          this.wxAipayMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
        }
      }
      this.pendingWxAipayMcc = null;
    },

    // 解析待处理的银联 MCC 编码
    resolvePendingYlMcc() {
      if (this.ylMccData.length === 0) return;

      // 如果有待处理的MCC，使用待处理的值
      const mccToResolve = this.pendingYlMcc || this.ylMcc;
      if (mccToResolve) {
        const selectedItem = this.ylMccData.find(item => item['MCC码'] === mccToResolve);
        if (selectedItem) {
          this.ylMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
        }
      }
      this.pendingYlMcc = null;
    },

    // 解析待处理的地区编码（经营区和银行开户地）
    resolvePendingRegionCodes() {
      if (Object.keys(this.regionData).length === 0) return;

      // 解析经营区编码
      if (this.pendingRegionCodes) {
        const { provId, areaId, districtId } = this.pendingRegionCodes;
        const regionNames = this.findRegionNamesByCode(provId, areaId, districtId);
        if (regionNames) {
          this.tempRegion.province = regionNames.province;
          this.tempRegion.city = regionNames.city;
          this.tempRegion.district = regionNames.district;
          this.regionText = `${regionNames.province} / ${regionNames.city}` + (regionNames.district ? ` / ${regionNames.district}` : '');
          // 设置 region 数组，校验时会用到
          this.region = [regionNames.province, regionNames.city, regionNames.district];
        }
        this.pendingRegionCodes = null;
      }

      // 解析银行开户地编码
      if (this.pendingBankRegionCodes) {
        const { provId, areaId } = this.pendingBankRegionCodes;
        const regionNames = this.findRegionNamesByCode(provId, areaId, null);
        if (regionNames) {
          this.tempBankRegion.province = regionNames.province;
          this.tempBankRegion.provinceCode = provId;
          this.tempBankRegion.city = regionNames.city;
          this.tempBankRegion.cityCode = areaId;
          this.bankRegionText = `${regionNames.province} / ${regionNames.city}`;
        }
        this.pendingBankRegionCodes = null;
      }
    },

    // ========== MCC选择器相关方法 ==========
    // 搜索MCC
    searchMcc() {
      const keyword = this.mccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredMccList = this.mccData;
        return;
      }

      this.filteredMccList = this.mccData.filter(item => {
        const name = (item['HFMCC名称'] || '').toLowerCase();
        const code = (item['HFMCC code'] || '').toLowerCase();
        const category = (item['HFMCC大类名称'] || '').toLowerCase();
        const subCategory = (item['HFMCC小类名称'] || '').toLowerCase();

        return name.includes(keyword) ||
               code.includes(keyword) ||
               category.includes(keyword) ||
               subCategory.includes(keyword);
      });
    },

    // 选择MCC
    selectMcc(item) {
      this.tempMcc = item['HFMCC code'];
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

      const selectedItem = this.mccData.find(item => item['HFMCC code'] === this.tempMcc);
      if (selectedItem) {
        this.mcc = this.tempMcc;
        this.mccText = `${selectedItem['HFMCC名称']}`;
      }

      this.showMccPicker = false;
      this.mccSearchKeyword = '';
      this.filteredMccList = this.mccData;
    },

    // ========== 微信支付宝类目选择器相关方法 ==========
    // 搜索微信支付宝类目
    searchWxAipayMcc() {
      const keyword = this.wxAipayMccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredWxAipayMccList = this.wxAipayMccData;
        return;
      }

      this.filteredWxAipayMccList = this.wxAipayMccData.filter(item =>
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

    // 确认微信支付宝类目选择
    confirmWxAipayMcc() {
      if (!this.tempWxAipayMcc) {
        uni.showToast({
          title: '请选择微信支付宝类目',
          icon: 'none'
        });
        return;
      }

      const selectedItem = this.wxAipayMccData.find(item => item['MCC码'] === this.tempWxAipayMcc);
      if (selectedItem) {
        this.wxAipayMcc = selectedItem['MCC码'];
        this.wxAipayMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
      }

      this.showWxAipayMccPicker = false;
      this.wxAipayMccSearchKeyword = '';
      this.filteredWxAipayMccList = this.wxAipayMccData;
    },

    // ========== 银联银行卡类目选择器相关方法 ==========
    // 搜索银联银行卡类目
    searchYlMcc() {
      const keyword = this.ylMccSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredYlMccList = this.ylMccData;
        return;
      }

      this.filteredYlMccList = this.ylMccData.filter(item =>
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

    // 确认银联银行卡类目选择
    confirmYlMcc() {
      if (!this.tempYlMcc) {
        uni.showToast({
          title: '请选择银联银行卡类目',
          icon: 'none'
        });
        return;
      }

      const selectedItem = this.ylMccData.find(item => item['MCC码'] === this.tempYlMcc);
      if (selectedItem) {
        this.ylMcc = selectedItem['MCC码'];
        this.ylMccText = selectedItem['经营类目三级'] || selectedItem['经营类目二级'] || selectedItem['经营类目一级'];
      }

      this.showYlMccPicker = false;
      this.ylMccSearchKeyword = '';
      this.filteredYlMccList = this.ylMccData;
    },

    // ========== 地区选择器相关方法 ==========
    // 搜索地区
    searchRegion() {
      const keyword = this.regionSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredRegionList = [];
        return;
      }

      const results = [];

      // 遍历所有省市区
      for (const [provinceName, provinceData] of Object.entries(this.regionData)) {
        const provinceCode = provinceData.val;

        // 匹配省份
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

        // 遍历城市
        if (provinceData.items) {
          for (const [cityName, cityData] of Object.entries(provinceData.items)) {
            const cityCode = cityData.val;

            // 匹配城市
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

            // 遍历区县
            if (cityData.items) {
              for (const [districtName, districtCode] of Object.entries(cityData.items)) {
                // 匹配区县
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

    // 从搜索结果中选择地区
    selectRegionFromSearch(item) {
      this.tempRegion = {
        province: item.province,
        provinceCode: item.provinceCode,
        city: item.city,
        cityCode: item.cityCode,
        district: item.district,
        districtCode: item.districtCode
      };

      // 如果选择的是完整的省市区，直接确认
      if (item.district) {
        this.confirmRegion();
      } else {
        // 否则清空搜索，进入级联选择模式
        this.regionSearchKeyword = '';
        this.filteredRegionList = [];

        // 设置当前数据
        if (item.province) {
          this.currentProvinceData = this.regionData[item.province];
          this.regionLevel = item.city ? 2 : 1;
        }

        if (item.city && this.currentProvinceData) {
          this.currentCityData = this.currentProvinceData.items[item.city];
        }
      }
    },

    // 选择省份
    selectProvince(name, data) {
      this.tempRegion.province = name;
      this.tempRegion.provinceCode = data.val;
      this.tempRegion.city = '';
      this.tempRegion.cityCode = '';
      this.tempRegion.district = '';
      this.tempRegion.districtCode = '';

      this.currentProvinceData = data;
      this.currentCityData = null;
      this.regionLevel = 1; // 自动切换到城市选择
    },

    // 选择城市
    selectCity(name, data) {
      this.tempRegion.city = name;
      this.tempRegion.cityCode = data.val;
      this.tempRegion.district = '';
      this.tempRegion.districtCode = '';

      this.currentCityData = data;
      this.regionLevel = 2; // 自动切换到区县选择
    },

    // 选择区县
    selectDistrict(name, code) {
      this.tempRegion.district = name;
      this.tempRegion.districtCode = code;
    },

    // 确认地区选择
    confirmRegion() {
      if (!this.tempRegion.province || !this.tempRegion.city || !this.tempRegion.district) {
        uni.showToast({
          title: '请选择完整的省市区',
          icon: 'none'
        });
        return;
      }

      this.regionText = `${this.tempRegion.province} / ${this.tempRegion.city} / ${this.tempRegion.district}`;
      this.region = [this.tempRegion.province, this.tempRegion.city, this.tempRegion.district];

      this.showRegionPicker = false;
      this.regionSearchKeyword = '';
      this.filteredRegionList = [];
    },

    // 获取省份代码
    getProvId() {
      return this.tempRegion.provinceCode || '';
    },

    // 获取城市代码
    getAreaId() {
      return this.tempRegion.cityCode || '';
    },

    // 获取地区代码
    getDistrictId() {
      return this.tempRegion.districtCode || '';
    },

    // ========== 银行省市选择相关方法 ==========

    // 搜索银行省市
    searchBankRegion() {
      const keyword = this.bankRegionSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredBankRegionList = [];
        return;
      }

      const results = [];

      for (const [provinceName, provinceData] of Object.entries(this.regionData)) {
        const provinceCode = provinceData.val;

        // 匹配省份
        if (provinceName.toLowerCase().includes(keyword)) {
          results.push({
            fullPath: provinceName,
            province: provinceName,
            provinceCode: provinceCode,
            city: '',
            cityCode: ''
          });
        }

        // 遍历城市
        if (provinceData.items) {
          for (const [cityName, cityData] of Object.entries(provinceData.items)) {
            const cityCode = cityData.val;

            // 匹配城市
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

    // 从搜索结果中选择银行省市
    selectBankRegionFromSearch(item) {
      this.tempBankRegion = {
        province: item.province,
        provinceCode: item.provinceCode,
        city: item.city,
        cityCode: item.cityCode
      };

      // 如果选择的是完整的省市，直接确认
      if (item.city) {
        this.confirmBankRegion();
      } else {
        // 否则清空搜索，进入级联选择模式
        this.bankRegionSearchKeyword = '';
        this.filteredBankRegionList = [];

        // 设置当前数据
        if (item.province) {
          this.currentBankProvinceData = this.regionData[item.province];
          this.bankRegionLevel = 1; // 进入城市选择
        }
      }
    },

    // 选择银行所在省份
    selectBankProvince(name, data) {
      this.tempBankRegion.province = name;
      this.tempBankRegion.provinceCode = data.val;
      this.tempBankRegion.city = '';
      this.tempBankRegion.cityCode = '';

      this.currentBankProvinceData = data;
      this.bankRegionLevel = 1; // 自动切换到城市选择
    },

    // 选择银行所在城市
    selectBankCity(name, data) {
      this.tempBankRegion.city = name;
      this.tempBankRegion.cityCode = data.val;
    },

    // 取消银行省市选择
    cancelBankRegion() {
      this.showBankRegionPicker = false;
      this.bankRegionSearchKeyword = '';
      this.filteredBankRegionList = [];
    },

    // 确认银行省市选择
    confirmBankRegion() {
      if (!this.tempBankRegion.province || !this.tempBankRegion.city) {
        uni.showToast({
          title: '请选择完整的省市',
          icon: 'none'
        });
        return;
      }

      this.bankRegionText = `${this.tempBankRegion.province} / ${this.tempBankRegion.city}`;
      this.cardInfo.provId = this.tempBankRegion.provinceCode;
      this.cardInfo.areaId = this.tempBankRegion.cityCode;

      this.showBankRegionPicker = false;
      this.bankRegionSearchKeyword = '';
      this.filteredBankRegionList = [];
    },

    // ========== 银行选择相关方法 ==========

    // 搜索银行
    searchBank() {
      const keyword = this.bankSearchKeyword.trim().toLowerCase();
      if (!keyword) {
        this.filteredBankList = this.bankList;
        return;
      }

      this.filteredBankList = this.bankList.filter(bank =>
        bank.name.toLowerCase().includes(keyword) ||
        bank.code.includes(keyword)
      );
    },

    // 选择银行
    selectBank(item) {
      this.tempBankCode = item.code;
    },

    // 确认银行选择
    confirmBank() {
      if (!this.tempBankCode) {
        uni.showToast({
          title: '请选择银行',
          icon: 'none'
        });
        return;
      }

      const selectedBank = this.bankList.find(b => b.code === this.tempBankCode);
      if (selectedBank) {
        this.bankText = selectedBank.name;
        this.cardInfo.bankCode = selectedBank.code;
      }

      this.showBankPicker = false;
      this.bankSearchKeyword = '';
      this.filteredBankList = this.bankList;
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


    // 上传身份证正面照片
    async uploadIdCardFront() {
      try {
        const res = await uni.chooseImage({
          count: 1,
          sizeType: ["original"],
          sourceType: ["album", "camera"],
        });

        if (res.tempFilePaths.length > 0) {
          const tempFilePath = res.tempFilePaths[0];
          const fileSize = res.tempFiles && res.tempFiles[0] ? res.tempFiles[0].size : 0;
          // 检查文件大小，限制2M
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({
              title: "图片大小不能超过2M",
              icon: "none",
            });
            return;
          }
          // 调用识别接口，传入文件大小用于判断是否跳过OCR
          await this.recognizeIdCard(tempFilePath, 'front', fileSize);
        }
      } catch (error) {
        console.error("选择图片失败:", error);
        uni.showToast({
          title: "选择图片失败",
          icon: "none",
        });
      }
    },

    // 上传身份证反面照片
    async uploadIdCardBack() {
      try {
        const res = await uni.chooseImage({
          count: 1,
          sizeType: ["original"],
          sourceType: ["album", "camera"],
        });

        if (res.tempFilePaths.length > 0) {
          const tempFilePath = res.tempFilePaths[0];
          const fileSize = res.tempFiles && res.tempFiles[0] ? res.tempFiles[0].size : 0;
          // 检查文件大小，限制2M
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({
              title: "图片大小不能超过2M",
              icon: "none",
            });
            return;
          }
          // 调用识别接口，传入文件大小用于判断是否跳过OCR
          await this.recognizeIdCard(tempFilePath, 'back', fileSize);
        }
      } catch (error) {
        console.error("选择图片失败:", error);
        uni.showToast({
          title: "选择图片失败",
          icon: "none",
        });
      }
    },

    // 上传银行卡照片
    async uploadBankCard() {
      try {
        const res = await uni.chooseImage({
          count: 1,
          sizeType: ["original"],
          sourceType: ["album", "camera"],
        });

        if (res.tempFilePaths.length > 0) {
          const tempFilePath = res.tempFilePaths[0];
          const fileSize = res.tempFiles && res.tempFiles[0] ? res.tempFiles[0].size : 0;
          // 检查文件大小，限制2M
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({
              title: "图片大小不能超过2M",
              icon: "none",
            });
            return;
          }
          // 调用识别接口，传入文件大小用于判断是否跳过OCR
          await this.recognizeBankCard(tempFilePath, fileSize);
        }
      } catch (error) {
        console.error("选择图片失败:", error);
        uni.showToast({
          title: "选择图片失败",
          icon: "none",
        });
      }
    },

    // 调用微信官方身份证识别接口
    async recognizeIdCard(imagePath, type, fileSize = 0) {
      try {
        uni.showLoading({ title: "上传中..." });

        // 1. 判断是正面还是反面
        const isFront = (type === 'front');

        // 2. 先上传图片到服务器保存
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

        // 3. 更新图片预览
        const picUrl = imageUtil.getImageUrl(uploadResult.url);
        if (isFront) {
          this.legalCertFrontPic = picUrl;
        } else {
          this.legalCertBackPic = picUrl;
        }

        // 3.1 渐进式表单：上传身份证照片后显示其他字段
        if (!this.showIdCardFields) {
          this.showIdCardFields = true;
          console.log('[渐进式表单] 身份证照片已上传，显示身份证其他字段');
        }

        // 4. 检查文件大小，超过2M跳过OCR
        if (fileSize > 2 * 1024 * 1024) {
          uni.showToast({
            title: '图片超过2M，无法使用OCR识别',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 5. 调用OCR识别
        uni.showLoading({ title: "识别中..." });
        const ocrResult = await this.callIdCardOcr(imagePath, isFront);
        console.log('身份证OCR识别结果:', ocrResult);

        // 6. 将OCR识别结果赋值到表单字段
        if (ocrResult) {
          if (isFront) {
            // 处理正面信息
            if (ocrResult.name) {
              this.realName = ocrResult.name;
              this.cardInfo.cardName = ocrResult.name;
            }
            if (ocrResult.idNumber) {
              this.idCardNumber = ocrResult.idNumber;
              this.cardInfo.certNo = ocrResult.idNumber;
            }
            if (ocrResult.address) {
              this.legalAddr = ocrResult.address;
            }
          } else {
            // 处理反面信息（有效期）
            if (ocrResult.issueDate) {
              this.legalCertBeginDate = ocrResult.issueDate;
              // 同步设置结算账户的证件有效期开始日期
              this.cardInfo.certBeginDate = ocrResult.issueDate;
            }
            if (ocrResult.expirationDate) {
              // 判断是否为长期有效
              if (ocrResult.expirationDate === '长期' || ocrResult.expirationDate.includes('长期')) {
                // 设置为长期有效
                this.legalCertValidityType = '1';
                this.legalCertEndDate = '';
                // 同步设置结算账户
                this.cardInfo.certValidityType = '1';
                this.cardInfo.certEndDate = '';
                this.certValidityText = '长期有效';
              } else {
                // 设置为非长期有效
                this.legalCertValidityType = '0';
                this.legalCertEndDate = ocrResult.expirationDate;
                // 同步设置结算账户
                this.cardInfo.certValidityType = '0';
                this.cardInfo.certEndDate = ocrResult.expirationDate;
                this.certValidityText = '非长期有效';
              }
            }
          }
          this.syncDerivedFields(true);
        }
      } catch (error) {
        console.error("身份证OCR识别失败:", error);
        uni.showToast({
          title: "OCR识别失败，请手动填写",
          icon: "none",
        });
      } finally {
        uni.hideLoading();
      }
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

    // 调用微信官方银行卡识别接口
    async recognizeBankCard(imagePath, fileSize = 0) {
      try {
        uni.showLoading({ title: "上传中..." });

        // 1. 先上传图片到服务器保存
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
        this.settleCardFrontPic = imageUtil.getImageUrl(uploadResult.url);

        // 2.1 渐进式表单：上传结算卡照片后显示其他字段
        if (!this.showSettleFields) {
          this.showSettleFields = true;
          console.log('[渐进式表单] 结算卡照片已上传，显示结算账户其他字段');
        }

        // 3. 检查文件大小，超过2M跳过OCR
        if (fileSize > 2 * 1024 * 1024) {
          uni.showToast({
            title: '图片超过2M，无法使用OCR识别',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        // 4. 调用OCR识别
        uni.showLoading({ title: "识别中..." });
        const ocrResult = await this.callBankCardOcr(imagePath);
        console.log('银行卡OCR识别结果:', ocrResult);

        // 5. 将OCR识别结果赋值到表单字段
        if (ocrResult) {
          if (ocrResult.bankCardNumber) {
            this.cardInfo.cardNo = ocrResult.bankCardNumber;
          }
        }

        // 同步持卡人证件号码（如果身份证已识别）
        if (this.idCardNumber) {
          this.cardInfo.certNo = this.idCardNumber;
        }
      } catch (error) {
        console.error("银行卡OCR识别失败:", error);
        uni.showToast({
          title: "OCR识别失败，请手动填写",
          icon: "none",
        });
      } finally {
        uni.hideLoading();
      }
    },

    // 根据银行名称获取银行代码
    getBankCode(bankName) {
      const bankCodeMap = {
        '中国工商银行': '01020000',
        '中国农业银行': '01030000',
        '中国银行': '01040000',
        '中国建设银行': '01050000',
        '交通银行': '03010000',
        '招商银行': '03080000',
        '浦发银行': '03100000',
        '民生银行': '03050000',
        '兴业银行': '03090000',
        '光大银行': '03030000',
        '华夏银行': '03040000',
        '中信银行': '03020000',
        '平安银行': '03070000',
        '广发银行': '03060000',
        '中国邮政储蓄银行': '04030000',
        '北京银行': '04031000',
        '上海银行': '04012900',
        '江苏银行': '04014400',
        '宁波银行': '04083320',
        '南京银行': '04043000',
        '杭州银行': '04033300',
        '成都银行': '04026500',
        '重庆银行': '04016300',
        '长沙银行': '04015500',
        '哈尔滨银行': '04022600',
        '大连银行': '04022200',
        '盛京银行': '04012400',
        '天津银行': '04031100',
        '河北银行': '04021200',
        '晋商银行': '04011600',
        '包商银行': '04011900',
        '内蒙古银行': '04041900'
      };

      // 模糊匹配银行名称
      for (const [key, bankCode] of Object.entries(bankCodeMap)) {
        if (bankName.includes(key) || key.includes(bankName)) {
          return bankCode;
        }
      }

      // 如果没找到匹配的，返回空字符串
      return '';
    },

    // 删除图片
    deleteIdCardImage(type) {
      if (type === "front") {
        this.legalCertFrontPic = "";
      } else if (type === "back") {
        this.legalCertBackPic = "";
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
      // 不再设置证件有效期开始日期的默认值，由用户手动选择
    },
    handleBack() {
      if (this.currentStep > 1) {
        this.currentStep--;
      } else {
        uni.navigateBack();
      }
    },
    changeStep(step) {
      if (step < this.currentStep) {
        this.currentStep = step;
      }
    },
    prevStep() {
      if (this.currentStep > 1) {
        this.currentStep--;
      }
    },
    nextStep() {
      if (this.validateCurrentStep()) {
        this.currentStep++;
      }
    },
    validateCurrentStep() {
      // ========== 模块1：身份证信息 ==========
      // 身份证模块始终显示，但其他字段可能隐藏（showIdCardFields 控制）
      const idCardErrors = [];

      // 照片上传始终验证
      if (!this.legalCertFrontPic || !this.legalCertBackPic) {
        idCardErrors.push("上传身份证正反面照片");
      }
      // 只有当其他字段显示时才验证
      if (this.showIdCardFields) {
        if (!this.idCardNumber || !validateIdCard(this.idCardNumber)) {
          idCardErrors.push("填写正确的身份证号码");
        }
        if (!this.legalAddr) {
          idCardErrors.push("填写身份证地址");
        }
        if (!this.legalCertBeginDate) {
          idCardErrors.push("选择证件有效期开始日期");
        }
        if (this.legalCertValidityType === "0" && !this.legalCertEndDate) {
          idCardErrors.push("选择证件有效期截止日期");
        }
      }

      if (idCardErrors.length > 0) {
        this.showModuleError('身份证信息', idCardErrors);
        return false;
      }

      // ========== 模块2：结算账户信息 ==========
      // 只有当模块显示时才验证（showSettleSection 控制）
      if (this.showSettleSection) {
        const settleErrors = [];

        // 照片上传始终验证（模块显示时）
        if (!this.settleCardFrontPic) {
          settleErrors.push("上传结算卡正面照片");
        }
        // 只有当其他字段显示时才验证（showSettleFields 控制）
        if (this.showSettleFields) {
          if (!this.cardInfo.cardNo) {
            settleErrors.push("填写银行卡号");
          }
          if (!this.cardInfo.areaId) {
            settleErrors.push("选择银行开户地");
          }
          if (!this.cardInfo.bankCode) {
            settleErrors.push("选择银行");
          }
        }

        if (settleErrors.length > 0) {
          this.showModuleError('结算账户信息', settleErrors);
          return false;
        }
      }

      // ========== 模块3：经营信息 ==========
      // 只有当模块显示时才验证（showBusinessSection 控制）
      if (this.showBusinessSection) {
        const businessErrors = [];

        if (!this.contactMobileNo || !validatePhone(this.contactMobileNo)) {
          businessErrors.push("填写正确的手机号");
        }
        if (!this.contactEmail) {
          businessErrors.push("填写电子邮箱");
        }
        if (!this.mcc) {
          businessErrors.push("选择所属行业(MCC)");
        }
        if (!this.wxAipayMcc) {
          businessErrors.push("选择微信支付宝类目");
        }
        if (!this.ylMcc) {
          businessErrors.push("选择银联银行卡类目");
        }
        if (!this.region || this.region.length < 3) {
          businessErrors.push("选择经营区（省市区）");
        }
        // 商户名称（自动同步，但仍需校验）
        if (!this.regName) {
          businessErrors.push("填写商户名称");
        }
        // 经营详细地址（线下场景必填）
        if ((this.sceneType === "OFFLINE" || this.sceneType === "ALL") && (!this.detailAddr || this.detailAddr.trim() === "")) {
          businessErrors.push("填写经营详细地址");
        }
        // 商户简称格式校验（选填）
        if (this.shortName && this.shortName.length < 4) {
          businessErrors.push("商户简称最少4个字符");
        }
        // 商户主页URL格式校验（选填）
        if (this.merUrl) {
          const urlReg = /^(https?:\/\/)?[a-zA-Z0-9][a-zA-Z0-9\-.]*\.[a-zA-Z0-9\-.]+[a-zA-Z](\/[^\s]*)?$/;
          if (!urlReg.test(this.merUrl)) {
            businessErrors.push("商户主页URL格式错误");
          }
        }

        if (businessErrors.length > 0) {
          this.showModuleError('经营信息', businessErrors);
          return false;
        }
      }

      // ========== 模块4：店铺照片（仅线下场景） ==========
      // 只有当模块显示时才验证（showStoreSection 控制）
      if (this.showStoreSection && (this.sceneType === 'OFFLINE' || this.sceneType === 'ALL')) {
        const storeErrors = [];

        if (!this.storeHeaderPic) {
          storeErrors.push("上传店铺门头照");
        }
        if (!this.storeIndoorPic) {
          storeErrors.push("上传店铺内景照");
        }
        if (!this.storeCashierDeskPic) {
          storeErrors.push("上传收银台照片");
        }

        if (storeErrors.length > 0) {
          this.showModuleError('店铺照片', storeErrors);
          return false;
        }
      }

      return true;
    },
    // 显示模块错误提示（每个字段一行，带序号）
    showModuleError(moduleName, errors) {
      this.errorModalTitle = `请完善【${moduleName}】`;
      this.errorModalList = errors;
      this.showErrorModal = true;
    },
    onRegionChange(e) {
      this.region = e.detail.value;
    },
    onCertBeginDateChange(e) {
      this.legalCertBeginDate = e.detail.value;
      this.touchedLegalCertBeginDate = true;
      this.syncDerivedFields(true);
    },
    onCertEndDateChange(e) {
      this.legalCertEndDate = e.detail.value;
      this.touchedLegalCertEndDate = true;
      this.syncDerivedFields(true);
    },
    onSceneTypeChange(e) {
      const index = e.detail.value;
      this.sceneType = this.sceneTypeOptions[index].value;
      this.sceneTypeText = this.sceneTypeOptions[index].text;
    },
    onCertTypeChange(e) {
      const index = e.detail.value;
      this.cardInfo.certType = this.certTypeOptions[index].value;
      this.certTypeText = this.certTypeOptions[index].text;
    },
    onCertValidityChange(e) {
      const index = e.detail.value;
      this.cardInfo.certValidityType = this.certValidityOptions[index].value;
      this.certValidityText = this.certValidityOptions[index].text;
      this.touchedCardCertValidity = true;
      // 如果选择长期有效，清空截止日期
      if (this.cardInfo.certValidityType === '1') {
        this.cardInfo.certEndDate = '';
      }
    },
    onCardCertBeginDateChange(e) {
      this.cardInfo.certBeginDate = e.detail.value;
      this.touchedCardCertBegin = true;
    },
    onCardCertEndDateChange(e) {
      this.cardInfo.certEndDate = e.detail.value;
      this.touchedCardCertEnd = true;
    },

    // 职业选择器change事件
    onOccupationChange(e) {
      const index = e.detail.value;
      this.occupation = this.occupationOptions[index].value;
      this.occupationText = this.occupationOptions[index].text;
    },

    // 身份证有效期类型change事件
    onLegalCertValidityTypeChange(e) {
      const index = e.detail.value;
      this.legalCertValidityType = this.legalCertValidityOptions[index].value;
      this.legalCertValidityText = this.legalCertValidityOptions[index].text;
      this.touchedLegalCertValidityType = true;
      this.syncDerivedFields(true);

      // 如果选择长期有效，清空截止日期
      if (this.legalCertValidityType === "1") {
        this.legalCertEndDate = "";
      }
    },

    // 通知方式选择器change事件
    onSmsSendFlagChange(e) {
      const index = e.detail.value;
      this.smsSendFlag = this.smsSendFlagOptions[index].value;
      this.smsSendFlagText = this.smsSendFlagOptions[index].text;
    },

    // 店铺门头照上传
    async uploadStoreHeaderPic() {
      const tempFilePath = await this.chooseImage("temp");
      if (tempFilePath) {
        try {
          uni.showLoading({title: '上传中...'});
          const uploadResult = await this.uploadFile(tempFilePath, "temp");
          this.storeHeaderPic = imageUtil.getImageUrl(uploadResult.url);
        } catch (error) {
          console.error("店铺门头照上传失败:", error);
          uni.showToast({
            title: error.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
        } finally {
          uni.hideLoading();
        }
      }
    },

    // 店铺内景照上传
    async uploadStoreIndoorPic() {
      const tempFilePath = await this.chooseImage("temp");
      if (tempFilePath) {
        try {
          uni.showLoading({title: '上传中...'});
          const uploadResult = await this.uploadFile(tempFilePath, "temp");
          this.storeIndoorPic = imageUtil.getImageUrl(uploadResult.url);
        } catch (error) {
          console.error("店铺内景照上传失败:", error);
          uni.showToast({
            title: error.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
        } finally {
          uni.hideLoading();
        }
      }
    },

    // 收银台照片上传
    async uploadStoreCashierDeskPic() {
      const tempFilePath = await this.chooseImage("temp");
      if (tempFilePath) {
        try {
          uni.showLoading({title: '上传中...'});
          const uploadResult = await this.uploadFile(tempFilePath, "temp");
          this.storeCashierDeskPic = imageUtil.getImageUrl(uploadResult.url);
        } catch (error) {
          console.error("收银台照片上传失败:", error);
          uni.showToast({
            title: error.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
        } finally {
          uni.hideLoading();
        }
      }
    },

    // 银行卡正面上传
    async uploadSettleCardFront() {
      const tempFilePath = await this.chooseImage("temp");
      if (tempFilePath) {
        try {
          uni.showLoading({title: '上传中...'});
          const uploadResult = await this.uploadFile(tempFilePath, "temp");
          this.settleCardFrontPic = imageUtil.getImageUrl(uploadResult.url);
        } catch (error) {
          console.error("银行卡正面上传失败:", error);
          uni.showToast({
            title: error.message || '图片上传失败',
            icon: 'none',
            duration: 2000
          });
        } finally {
          uni.hideLoading();
        }
      }
    },
    deleteImage(type) {
      if (type === "front") {
        this.legalCertFrontPic = "";
      } else if (type === "back") {
        this.legalCertBackPic = "";
      } else if (type === "settleFront") {
        this.settleCardFrontPic = "";
      } else if (type === "storeHeader") {
        this.storeHeaderPic = "";
      } else if (type === "storeIndoor") {
        this.storeIndoorPic = "";
      } else if (type === "storeCashier") {
        this.storeCashierDeskPic = "";
      }
    },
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
          // 检查文件大小，限制2M
          const fileSize = res.tempFiles && res.tempFiles[0] ? res.tempFiles[0].size : 0;
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({
              title: "图片大小不能超过2M",
              icon: "none",
            });
            return null;
          }

          if (field !== "temp") {
            this[field] = tempFilePath;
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
      // ====== 测试绕过：跳过所有前端校验，直接提交 ======
      if (this.isSubmitting) return;
      // ====== 测试结束，上线前改回：if (!this.validateCurrentStep() || this.isSubmitting) return; ======

      this.isSubmitting = true;

      try {
        // 收集需要上传的图片和已有的图片URL
        const uploadTasks = [];
        const imageFields = {};

        // 辅助函数：检查是否需要上传（blob URL需要上传，http URL不需要）
        const needsUpload = (imageUrl) => {
          return imageUrl && imageUrl.indexOf('http') === -1;
        };

        // 辅助函数：从URL中提取文件ID
        const getFileIdFromUrl = (imageUrl) => {
          if (!imageUrl) return null;
          // 从URL中提取文件名作为fileId
          const parts = imageUrl.split('/');
          return parts[parts.length - 1];
        };

        // 处理身份证人像面
        if (this.legalCertFrontPic) {
          if (needsUpload(this.legalCertFrontPic)) {
            uploadTasks.push(this.uploadFile(this.legalCertFrontPic, "legalCertFrontPic"));
          } else {
            imageFields.legal_cert_front_pic = this.legalCertFrontPic;
          }
        }

        // 处理身份证国徽面
        if (this.legalCertBackPic) {
          if (needsUpload(this.legalCertBackPic)) {
            uploadTasks.push(this.uploadFile(this.legalCertBackPic, "legalCertBackPic"));
          } else {
            imageFields.legal_cert_back_pic = this.legalCertBackPic;
          }
        }

        // 处理银行卡正面
        if (this.settleCardFrontPic) {
          if (needsUpload(this.settleCardFrontPic)) {
            uploadTasks.push(this.uploadFile(this.settleCardFrontPic, "settleCardFrontPic"));
          } else {
            imageFields.settle_card_front_pic = this.settleCardFrontPic;
          }
        }

        // 上传店铺照片（线下场景）
        if (this.storeHeaderPic) {
          if (needsUpload(this.storeHeaderPic)) {
            uploadTasks.push(this.uploadFile(this.storeHeaderPic, "storeHeaderPic"));
          } else {
            imageFields.store_header_pic = this.storeHeaderPic;
          }
        }

        if (this.storeIndoorPic) {
          if (needsUpload(this.storeIndoorPic)) {
            uploadTasks.push(this.uploadFile(this.storeIndoorPic, "storeIndoorPic"));
          } else {
            imageFields.store_indoor_pic = this.storeIndoorPic;
          }
        }

        if (this.storeCashierDeskPic) {
          if (needsUpload(this.storeCashierDeskPic)) {
            uploadTasks.push(this.uploadFile(this.storeCashierDeskPic, "storeCashierDeskPic"));
          } else {
            imageFields.store_cashier_desk_pic = this.storeCashierDeskPic;
          }
        }

        // 等待所有需要上传的图片上传完成
        if (uploadTasks.length > 0) {
          uni.showLoading({ title: '正在上传资料...', mask: true });
          const uploadResults = await Promise.all(uploadTasks);
          uni.hideLoading();
          // 将上传结果添加到imageFields
          uploadResults.forEach((result) => {
            if (result.field === 'legalCertFrontPic') {
              imageFields.legal_cert_front_pic = result.url;
            } else if (result.field === 'legalCertBackPic') {
              imageFields.legal_cert_back_pic = result.url;
            } else if (result.field === 'settleCardFrontPic') {
              imageFields.settle_card_front_pic = result.url;
            } else if (result.field === 'storeHeaderPic') {
              imageFields.store_header_pic = result.url;
            } else if (result.field === 'storeIndoorPic') {
              imageFields.store_indoor_pic = result.url;
            } else if (result.field === 'storeCashierDeskPic') {
              imageFields.store_cashier_desk_pic = result.url;
            }
          });
        }

        // 构建表单数据 - 按照个人商户进件接口文档格式

        // 编辑/新增统一自动赋值（提交前兜底）
        this.syncDerivedFields();

        // 处理 cardInfo，根据有效期类型决定截止日期的值
        const formattedCardInfo = {
          ...this.cardInfo,
          certBeginDate: this.formatDate(this.cardInfo.certBeginDate),
        };
        // 非长期有效时使用用户选择的日期，长期有效时使用固定的长期日期
        if (this.cardInfo.certValidityType !== '1') {
          formattedCardInfo.certEndDate = this.formatDate(this.cardInfo.certEndDate);
        } else {
          // 长期有效时传固定的长期日期
          formattedCardInfo.certEndDate = '20991231';
        }

        const formData = {
          req_seq_id: this.generateReqSeqId(),
          req_date: this.getCurrentDate(),
          // upper_huifu_id 移除，后端自动设置
          reg_name: this.regName || this.realName,                // 优先使用商户名称，没有则用法人姓名
          short_name: this.shortName || this.realName,            // 商户简称，默认使用姓名
          mcc: this.mcc,                                          // 保留，后端有默认值
          wx_aipay_mcc: this.wxAipayMcc,                          // 微信支付宝类目
          yl_mcc: this.ylMcc,                                     // 银联银行卡类目
          scene_type: this.sceneType,
          prov_id: this.getProvId(),                              // 修复
          area_id: this.getAreaId(),                              // 修复
          district_id: this.getDistrictId(),                      // 修复
          detail_addr: this.detailAddr,                           // 新增
          legal_cert_type: this.legalCertType,                     // 法人证件类型
          legal_cert_no: this.idCardNumber,
          legal_cert_begin_date: this.formatDate(this.legalCertBeginDate),
          legal_cert_validity_type: this.legalCertValidityType,   // 新增
          // legal_cert_end_date 条件添加（见下方）
          legal_addr: this.legalAddr,
          occupation: this.occupation,                            // 新增
          contact_mobile_no: this.contactMobileNo,
          contact_email: this.contactEmail,
          card_info: JSON.stringify(formattedCardInfo),           // 使用处理后的 cardInfo
          sms_send_flag: this.smsSendFlag,                        // 新增
          remarks: this.remarks,                                  // 新增
          // mer_url 仅在有值时传递
          ...(this.merUrl ? { mer_url: this.merUrl } : {}),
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
            fee_rate: parseFloat(this.cashConfig.fee_rate) > 0 ? this.cashConfig.fee_rate : "0.05",
            fix_amt: this.cashConfig.fix_amt || "0.00",
          }] : [this.cashConfig],
          // async_return_url 移除，后端已有默认值
          // 添加图片字段
          ...imageFields
        };

        // 法人证件截止日期：非长期有效时使用用户选择的日期，长期有效时使用固定的长期日期
        if (this.legalCertValidityType !== '1') {
          formData.legal_cert_end_date = this.formatDate(this.legalCertEndDate);
        } else {
          // 长期有效时传固定的长期日期
          formData.legal_cert_end_date = '20991231';
        }

        // 提交表单到后端接口（禁用自动 Toast，由 catch 块显示 Modal）
        let response;
        uni.showLoading({ title: '正在提交...', mask: true });
        try {
          if (this.isEdit && this.huifuId) {
            // 编辑模式：调用修改接口
            formData.huifu_id = this.huifuId;
            response = await this.$post("/merchant/onboard/modify/PERSONAL", formData, {
              showError: false
            });
          } else {
            // 新增模式
            response = await this.$post("/merchant/onboard/personal", formData, {
              showError: false
            });
          }
        } finally {
          uni.hideLoading();
        }

        console.log("提交成功", response);
        uni.showToast({
          title: "提交成功",
          icon: "success",
        });

        // 提交成功后立即跳转到审核状态页面（后端已异步处理，无需等待）
        setTimeout(() => {
          uni.redirectTo({
            url: `/subpages/maincertification/AuditStatus?type=personal`,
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
                  url: data.fileUrl || data.filePath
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

    // 生成请求流水号
    generateReqSeqId() {
      const now = new Date();
      const timestamp = now.getTime();
      const random = Math.floor(Math.random() * 1000).toString().padStart(3, '0');
      return `INDV${timestamp}${random}`;
    },

    // 获取当前日期
    getCurrentDate() {
      const now = new Date();
      const year = now.getFullYear();
      const month = (now.getMonth() + 1).toString().padStart(2, '0');
      const day = now.getDate().toString().padStart(2, '0');
      return `${year}${month}${day}`;
    },

    // 格式化日期为yyyyMMdd格式
    formatDate(dateStr) {
      if (!dateStr) return '';
      return dateStr.replace(/-/g, '');
    },

  },
};
</script>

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
  left: 0; right: 0; bottom: 0; top: 0;
  background: rgba(0,0,0,0.3);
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
  from { transform: translateY(100%);}
  to { transform: translateY(0);}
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

/* 错误提示弹窗样式 */
.error-modal {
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
}

.ocr-tips {
  display: flex;
  align-items: center;
  margin-bottom: 20rpx;
  padding: 10rpx 20rpx;
  background-color: #f0f8ff;
  border-radius: 8rpx;
  border-left: 4rpx solid #017afe;

  .tips-text {
    margin-left: 10rpx;
    font-size: 24rpx;
    color: #017afe;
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
  }

  .form-input {
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
    border-radius: 8rpx;
    padding: 0 20rpx;
    text-align: right;
  }

  .picker {
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
    border-radius: 8rpx;
    padding: 0 20rpx;
    display: flex;
    justify-content: flex-end;
    align-items: center;
    gap: 10rpx;
  }

  // MCC字段专用样式 - 支持横向滚动
  .picker-mcc {
    .mcc-text-wrapper {
      flex: 1;
      max-width: 350rpx;
      overflow: hidden;
      position: relative;
    }

    .mcc-text {
      display: inline-block;
      white-space: nowrap;
    }

    .mcc-scroll {
      animation: scroll-left 8s linear infinite;
      padding-right: 50rpx; // 为循环滚动预留空间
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

      //   .upload-placeholder:hover {
      //     background-color: #e6f7f7;
      //   }

      .upload-text {
        margin-top: 8px;
        font-size: 14px;
        color: #017afe;
      }

      .upload-tip {
        margin-top: 4px;
        font-size: 12px;
        color: #999;
      }

      .upload-tip {
        font-size: 24rpx;
        color: #999;
        margin-top: 10rpx;
      }

      .delete-icon {
        display: none;
      }
    }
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
.no-border-select ::v-deep .uni-data-select {
  border: none !important;
}
.no-border-select ::v-deep .uni-input-input {
  border: none !important;
  box-shadow: none !important;
}

// 字段提示文字样式
.field-hint {
  font-size: 22rpx;
  color: #999;
  margin-top: -5rpx;
  margin-bottom: 10rpx;
  padding-left: 0;
  line-height: 1.5;
}

// 多行文本输入框样式
.textarea-input {
  width: 100%;
  min-height: 120rpx;
  padding: 20rpx;
  font-size: 28rpx;
  border: 1rpx solid #eee;
  border-radius: 8rpx;
  background-color: #f9f9f9;
  margin-top: 10rpx;
  box-sizing: border-box;
}

// ========== 弹框选择器样式 ==========
.picker-popup {
  background: #fff;
  border-radius: 20rpx 20rpx 0 0;
  overflow: hidden;
}

.picker-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 30rpx 40rpx;
  border-bottom: 1rpx solid #eee;

  .picker-cancel,
  .picker-confirm {
    font-size: 28rpx;
    color: #017afe;
  }

  .picker-title {
    font-size: 32rpx;
    font-weight: 600;
    color: #333;
  }
}

.picker-search {
  padding: 20rpx 30rpx;
  background: #f5f5f5;
}

.picker-content {
  max-height: 60vh;
  background: #fff;
}

// MCC列表样式
.mcc-list {
  padding: 0 30rpx;
}

.mcc-item {
  padding: 30rpx 0;
  border-bottom: 1rpx solid #f0f0f0;

  &.active {
    background: #f0f8ff;
    border-radius: 8rpx;
    padding-left: 20rpx;
    padding-right: 20rpx;
  }

  .mcc-item-header {
    display: flex;
    align-items: center;
    margin-bottom: 10rpx;
    min-height: 40rpx;

    .mcc-name {
      font-size: 30rpx;
      color: #333;
      font-weight: 500;
      flex: 1;
      min-width: 0;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
      margin-right: 20rpx;
    }

    .mcc-code {
      font-size: 26rpx;
      color: #017afe;
      background: #e6f7ff;
      padding: 4rpx 12rpx;
      border-radius: 4rpx;
      flex-shrink: 0;
      white-space: nowrap;
    }
  }

  .mcc-item-detail {
    .mcc-category {
      font-size: 24rpx;
      color: #999;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }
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
    padding: 30rpx 40rpx;
    font-size: 30rpx;
    color: #333;
    border-bottom: 1rpx solid #f0f0f0;

    &:active {
      background: #f5f5f5;
    }
  }
}

.empty-tip {
  padding: 100rpx 0;
  text-align: center;
  font-size: 28rpx;
  color: #999;
}

// 银行列表样式
.bank-list {
  padding: 0;
}

.bank-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 30rpx 40rpx;
  border-bottom: 1rpx solid #f0f0f0;

  &:active {
    background: #f5f5f5;
  }

  &.active {
    background: #f0f8ff;

    .bank-name {
      color: #017afe;
    }
  }
}

.bank-item-content {
  flex: 1;
}

.bank-name {
  font-size: 30rpx;
  color: #333;
  margin-bottom: 8rpx;
}

.bank-code {
  font-size: 24rpx;
  color: #999;
}

@media (min-width: 768px) {
  .container {
    max-width: 500px;
    margin: 0 auto;
  }
}
</style>
