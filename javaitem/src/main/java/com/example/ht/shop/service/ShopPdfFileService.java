package com.example.ht.shop.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.common.PageList;
import com.example.ht.shop.entity.ShopPdfFile;

import java.util.List;

public interface ShopPdfFileService extends IService<ShopPdfFile> {

    /** 店铺启用的PDF文件分页（按sortOrder升序） */
    PageList<ShopPdfFile> pageEnabledByShopId(Long shopId, long page, long size);

    /** 店铺全部PDF文件列表（含禁用，按sortOrder升序） */
    List<ShopPdfFile> listAllByShopId(Long shopId);

    /** 新增PDF文件记录 */
    ShopPdfFile createFile(ShopPdfFile file);

    /** 更新PDF文件记录（展示文件名/排序/状态） */
    ShopPdfFile updateFile(Long id, ShopPdfFile file);

    /** 逻辑删除PDF文件记录 */
    void deleteFile(Long id);

    /** 批量填充文件访问地址fileUrl（由docId关联sys_doc解析） */
    void fillFileUrls(List<ShopPdfFile> files);
}
