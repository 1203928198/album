package com.example.ht.common.util;

import lombok.extern.slf4j.Slf4j;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 感知哈希(pHash)工具类
 * 基于DCT(离散余弦变换)算法，生成64bit图片指纹
 * 用于检测视觉上相似但二进制不同的图片
 */
@Slf4j
public class PerceptualHashUtil {

    /** DCT 计算尺寸 */
    private static final int HASH_SIZE = 8;
    /** 缩放目标尺寸 (需要 >= HASH_SIZE*4 以保证DCT精度) */
    private static final int RESIZE_SIZE = 32;

    private PerceptualHashUtil() {}

    /**
     * 计算图片的感知哈希值
     *
     * @param imageBytes 图片文件字节数组
     * @return 64bit pHash 值，计算失败返回 null
     */
    public static Long computePhash(byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }
        try (InputStream is = new ByteArrayInputStream(imageBytes)) {
            BufferedImage image = ImageIO.read(is);
            if (image == null) {
                log.warn("无法解析图片，跳过pHash计算");
                return null;
            }
            return computePhash(image);
        } catch (IOException e) {
            log.warn("计算pHash失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 计算 BufferedImage 的感知哈希值
     */
    public static Long computePhash(BufferedImage image) {
        if (image == null) return null;

        try {
            // 1. 缩小到 32x32 并转灰度
            double[][] grayPixels = resizeAndGrayscale(image, RESIZE_SIZE);

            // 2. DCT 变换
            double[][] dctResult = applyDCT(grayPixels);

            // 3. 取左上角 8x8 低频分量
            double[] lowFreq = new double[HASH_SIZE * HASH_SIZE];
            for (int y = 0; y < HASH_SIZE; y++) {
                for (int x = 0; x < HASH_SIZE; x++) {
                    lowFreq[y * HASH_SIZE + x] = dctResult[y][x];
                }
            }

            // 4. 计算中位数（排除DC分量 [0][0]）
            double[] sorted = new double[lowFreq.length - 1];
            System.arraycopy(lowFreq, 1, sorted, 0, sorted.length);
            java.util.Arrays.sort(sorted);
            double median = sorted[sorted.length / 2];

            // 5. 生成64bit哈希
            long hash = 0L;
            for (int i = 0; i < lowFreq.length; i++) {
                if (lowFreq[i] > median) {
                    hash |= (1L << (63 - i));
                }
            }

            return hash;
        } catch (Exception e) {
            log.warn("计算pHash异常: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 计算两个 pHash 之间的汉明距离
     *
     * @return 汉明距离 (0~64)，越小越相似
     */
    public static int hammingDistance(long hash1, long hash2) {
        return Long.bitCount(hash1 ^ hash2);
    }

    /**
     * 判断两个 pHash 是否表示相似图片
     *
     * @param threshold 汉明距离阈值，建议5
     */
    public static boolean isSimilar(long hash1, long hash2, int threshold) {
        return hammingDistance(hash1, hash2) <= threshold;
    }

    /**
     * 缩小图片并转为灰度矩阵
     */
    private static double[][] resizeAndGrayscale(BufferedImage image, int size) {
        BufferedImage resized = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, size, size, null);
        g.dispose();

        double[][] gray = new double[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int rgb = resized.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g2 = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                gray[y][x] = 0.299 * r + 0.587 * g2 + 0.114 * b;
            }
        }
        return gray;
    }

    /**
     * 二维 DCT-II 变换
     */
    private static double[][] applyDCT(double[][] matrix) {
        int n = matrix.length;
        double[][] result = new double[n][n];

        double[][] cosValues = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                cosValues[i][j] = Math.cos((2.0 * j + 1.0) * i * Math.PI / (2.0 * n));
            }
        }

        double[][] rowDCT = new double[n][n];
        for (int y = 0; y < n; y++) {
            for (int u = 0; u < n; u++) {
                double sum = 0.0;
                for (int x = 0; x < n; x++) {
                    sum += matrix[y][x] * cosValues[u][x];
                }
                double cu = (u == 0) ? 1.0 / Math.sqrt(2.0) : 1.0;
                rowDCT[y][u] = cu * sum * Math.sqrt(2.0 / n);
            }
        }

        for (int u = 0; u < n; u++) {
            for (int v = 0; v < n; v++) {
                double sum = 0.0;
                for (int y = 0; y < n; y++) {
                    sum += rowDCT[y][u] * cosValues[v][y];
                }
                double cv = (v == 0) ? 1.0 / Math.sqrt(2.0) : 1.0;
                result[v][u] = cv * sum * Math.sqrt(2.0 / n);
            }
        }

        return result;
    }
}
