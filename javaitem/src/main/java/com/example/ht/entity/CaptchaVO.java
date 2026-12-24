package com.example.ht.entity;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 验证码信息
 *
 * @author Michelle.Chung
 */
@Data
@AllArgsConstructor
public class CaptchaVO {
    private String uuid;
    private String img;
}
