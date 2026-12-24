package com.example.ht.storage.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.util.PerceptualHashUtil;
import com.example.ht.config.LocalFileConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.mapper.SysDocMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

/**
 * 历史图片 pHash 补算任务
 * 每天凌晨3点执行，每次处理500条，直到全部补算完成
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PhashBackfillTask {

    private final SysDocMapper sysDocMapper;
    private final LocalFileConfig localFileConfig;

    private static final int BATCH_SIZE = 500;

    @Scheduled(cron = "0 0 3 * * ?")
    public void backfillPhash() {
        log.info("【pHash补算】开始执行");

        List<SysDoc> docs = sysDocMapper.selectList(
                new LambdaQueryWrapper<SysDoc>()
                        .isNull(SysDoc::getPhash)
                        .eq(SysDoc::getDeleted, 0)
                        .eq(SysDoc::getStatus, 1)
                        .eq(SysDoc::getSourceType, 3)
                        .likeRight(SysDoc::getMimeType, "image/")
                        .last("LIMIT " + BATCH_SIZE)
        );

        if (docs.isEmpty()) {
            log.info("【pHash补算】没有需要处理的记录");
            return;
        }

        log.info("【pHash补算】本批次处理{}条记录", docs.size());

        int success = 0;
        int fail = 0;

        for (SysDoc doc : docs) {
            try {
                BufferedImage image = loadImage(doc);
                if (image == null) {
                    fail++;
                    continue;
                }

                Long phash = PerceptualHashUtil.computePhash(image);
                if (phash == null) {
                    fail++;
                    continue;
                }

                sysDocMapper.update(null,
                        new LambdaUpdateWrapper<SysDoc>()
                                .eq(SysDoc::getId, doc.getId())
                                .set(SysDoc::getPhash, phash));
                success++;

            } catch (Exception e) {
                log.warn("【pHash补算】处理doc id={}失败: {}", doc.getId(), e.getMessage());
                fail++;
            }
        }

        log.info("【pHash补算】本批次完成, 成功{}条, 失败{}条", success, fail);
    }

    private BufferedImage loadImage(SysDoc doc) {
        try {
            if (doc.getStorageType() == 1 && doc.getLocalKey() != null) {
                File file = new File(localFileConfig.getUploadPath(), doc.getLocalKey());
                if (file.exists()) {
                    return ImageIO.read(file);
                }
            }
            // COS 存储暂不处理，后续可扩展
            return null;
        } catch (Exception e) {
            log.warn("【pHash补算】加载图片失败 doc id={}: {}", doc.getId(), e.getMessage());
            return null;
        }
    }
}
