package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.Size;

/**
 * 用户信息更新DTO
 */
@Data
public class UserUpdateDTO {

    @Size(max = 50, message = "昵称长度不能超过50个字符")
    private String nickname;

    @Size(max = 100, message = "邮箱长度不能超过100个字符")
    private String email;

    @Size(max = 50, message = "微信号长度不能超过50个字符")
    private String wxNumber;

    @Size(max = 255, message = "二维码图片地址长度不能超过255个字符")
    private String qrCodeUrl;

    private Long qrCodeDocId;

    @Size(max = 50, message = "QQ号长度不能超过50个字符")
    private String qqNumber;

    @Size(max = 20, message = "手机号长度不能超过20个字符")
    private String phone;

    @Size(max = 200, message = "海外联系方式长度不能超过200个字符")
    private String overseasContact;

    @Size(max = 100, message = "头像名称长度不能超过100个字符")
    private String avatarName;

    private Long avatarDocId;

    private Integer gender;

    @Size(max = 50, message = "国家长度不能超过50个字符")
    private String country;

    @Size(max = 50, message = "省份长度不能超过50个字符")
    private String province;

    @Size(max = 50, message = "城市长度不能超过50个字符")
    private String city;

    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String memo;

    @Size(max = 100, message = "背景图名称长度不能超过100个字符")
    private String backgroundImageName;

    private String viewMode;
}
