package com.example.ht.marketing.service;

import com.example.ht.exception.BusinessException;
import com.example.ht.marketing.dto.MarketingView;
import com.example.ht.marketing.entity.MarketingActivity;
import com.example.ht.marketing.mapper.MarketingActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.Base64;

@Service @RequiredArgsConstructor @Slf4j
public class MarketingShareService {
    private final MarketingActivityMapper activities;
    private final MarketingService marketing;
    private final MarketingQrCodeService wx;
    private final com.example.ht.user.service.WeChatService links;

    public String qrcode(Long user,Long id,String token) {
        marketing.buyerDetail(user,id,token);
        MarketingActivity row=activities.selectById(id);
        if(row==null) throw new BusinessException(404,"活动不存在");
        validToken(row.getShareToken());
        byte[] bytes;
        try {
            bytes=wx.generate("subpages/marketing/detail",row.getShareToken());
        } catch (BusinessException upstream) {
            log.warn("营销活动{}小程序码生成失败",id,upstream);
            String hint=upstream.getMessage()!=null && upstream.getMessage().contains("invalid page")
                    ? "活动页面尚未发布，暂时无法生成分享海报"
                    : "活动小程序码生成失败，请稍后重试";
            BusinessException error=new BusinessException(400,hint);
            error.initCause(upstream);
            throw error;
        }
        if(bytes==null || bytes.length==0) throw new BusinessException(400,"活动小程序码生成失败");
        return "data:image/png;base64,"+Base64.getEncoder().encodeToString(bytes);
    }
    public String shortLink(Long user,Long id,String token) {
        marketing.buyerDetail(user,id,token);
        MarketingActivity row=activities.selectById(id);
        if(row==null) throw new BusinessException(404,"活动不存在");
        validToken(row.getShareToken());
        String link;
        try {
            // 临时复制/朋友圈文案入口；正式活动页可用后恢复直达。
            link=links.generateUrlLink("pages/index/index","marketingId="+id+"&shareToken="+row.getShareToken());
        } catch (BusinessException upstream) {
            log.warn("营销活动{}链接生成失败",id,upstream);
            BusinessException error=new BusinessException(400,"活动链接生成失败，请稍后重试");
            error.initCause(upstream);
            throw error;
        }
        if(link==null || link.trim().isEmpty()) throw new BusinessException(400,"活动链接生成失败");
        return link;
    }
    public MarketingView scene(Long user,String token) {
        validToken(token);
        MarketingActivity row=activities.findByShareToken(token);
        if(row==null) throw new BusinessException(404,"活动分享不存在");
        MarketingView view=marketing.buyerDetail(user,row.getId(),token);
        if("PRIVATE".equals(view.getAudience())) view.setShareToken(token);
        return view;
    }
    private void validToken(String token) {
        if(token==null || !token.matches("[a-f0-9]{32}")) throw new BusinessException(400,"活动分享标识无效");
    }
}
