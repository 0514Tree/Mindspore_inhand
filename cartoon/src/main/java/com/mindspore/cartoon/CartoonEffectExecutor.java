/**
 * Copyright 2021 Huawei Technologies Co., Ltd
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.mindspore.cartoon;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.Log;

/**
 * 图像卡通化效果执行器 v3
 * 支持8种模式：经典卡通、漫画风格、素描风格、彩色画、水彩画、像素风、霓虹灯、复古胶片
 */
public class CartoonEffectExecutor {
    private static final String TAG = "CartoonEffectExecutor";

    public static final int MODE_CARTOON = 0;
    public static final int MODE_COMIC = 1;
    public static final int MODE_SKETCH = 2;
    public static final int MODE_PAINTING = 3;
    public static final int MODE_WATERCOLOR = 4;
    public static final int MODE_PIXEL = 5;
    public static final int MODE_NEON = 6;
    public static final int MODE_VINTAGE = 7;

    private int blurRadius = 8;
    private int quantizeLevels = 8;
    private double edgeThreshold = 40;
    private int effectMode = MODE_CARTOON;

    public Bitmap execute(Bitmap input) {
        if (input == null) return null;
        long startTime = System.currentTimeMillis();

        Bitmap workingBitmap = input;
        int maxDim = 512;
        boolean wasScaled = false;
        if (input.getWidth() > maxDim || input.getHeight() > maxDim) {
            float scale = Math.min((float) maxDim / input.getWidth(), (float) maxDim / input.getHeight());
            workingBitmap = Bitmap.createScaledBitmap(input, Math.round(input.getWidth() * scale), Math.round(input.getHeight() * scale), true);
            wasScaled = true;
        }

        int width = workingBitmap.getWidth();
        int height = workingBitmap.getHeight();
        Log.i(TAG, "Processing: " + width + "x" + height + ", mode=" + effectMode);

        int[] pixels = new int[width * height];
        workingBitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int[] result;
        switch (effectMode) {
            case MODE_CARTOON:    result = processCartoon(pixels, width, height); break;
            case MODE_COMIC:      result = processComic(pixels, width, height); break;
            case MODE_SKETCH:     result = processSketch(pixels, width, height); break;
            case MODE_PAINTING:   result = processPainting(pixels, width, height); break;
            case MODE_WATERCOLOR: result = processWatercolor(pixels, width, height); break;
            case MODE_PIXEL:      result = processPixel(pixels, width, height); break;
            case MODE_NEON:       result = processNeon(pixels, width, height); break;
            case MODE_VINTAGE:    result = processVintage(pixels, width, height); break;
            default:              result = processCartoon(pixels, width, height);
        }

        Bitmap resultBitmap = createBitmap(result, width, height);
        if (wasScaled) {
            resultBitmap = Bitmap.createScaledBitmap(resultBitmap, input.getWidth(), input.getHeight(), true);
            workingBitmap.recycle();
        }

        Log.i(TAG, "Total time: " + (System.currentTimeMillis() - startTime) + "ms");
        return resultBitmap;
    }

    // ==================== 8种风格算法 ====================

    /** 经典卡通 - 模糊+量化+柔和边缘 */
    private int[] processCartoon(int[] pixels, int width, int height) {
        int[] smoothed = multiPassBlur(pixels, width, height, blurRadius, 3);
        int[] quantized = quantizeColors(smoothed, quantizeLevels);
        // 增强饱和度让卡通更鲜艳
        quantized = adjustSaturation(quantized, 1.2f);
        int[] edges = detectEdges(pixels, width, height, edgeThreshold);
        int[] softEdges = blurEdgeMask(edges, width, height, 1);
        return mergeWithSoftEdge(quantized, softEdges, 0.15f);
    }

    /** 漫画风格 - 强量化+粗边缘+高对比 */
    private int[] processComic(int[] pixels, int width, int height) {
        int[] smoothed = multiPassBlur(pixels, width, height, blurRadius, 4);
        int[] quantized = quantizeColors(smoothed, Math.max(4, quantizeLevels - 2));
        int[] contrasted = adjustContrast(quantized, 1.4f);
        contrasted = adjustSaturation(contrasted, 1.3f);
        int[] edges = detectEdges(pixels, width, height, edgeThreshold * 0.6);
        int[] thickEdges = dilateEdges(edges, width, height, 1);
        return mergeWithEdge(contrasted, thickEdges);
    }

    /** 素描风格 - 灰度+反色模糊+Color Dodge */
    private int[] processSketch(int[] pixels, int width, int height) {
        int[] gray = toGrayscale(pixels);
        int[] inverted = invertColors(gray);
        int[] blurred = multiPassBlur(inverted, width, height, blurRadius + 8, 5);
        int[] sketch = colorDodgeBlend(gray, blurred);
        // 轻微增强对比度让线条更清晰
        return adjustContrast(sketch, 1.2f);
    }

    /** 彩色画/油画 - 强模糊+量化+高饱和 */
    private int[] processPainting(int[] pixels, int width, int height) {
        int[] smoothed = multiPassBlur(pixels, width, height, blurRadius + 6, 6);
        smoothed = multiPassBlur(smoothed, width, height, blurRadius, 2);
        int[] quantized = quantizeColors(smoothed, Math.max(3, quantizeLevels - 2));
        int[] saturated = adjustSaturation(quantized, 1.6f);
        int[] edges = detectEdges(pixels, width, height, edgeThreshold * 1.5);
        int[] softEdges = blurEdgeMask(edges, width, height, 2);
        return mergeWithSoftEdge(saturated, softEdges, 0.3f);
    }

    /** 水彩画 - 柔和模糊+低饱和+水彩边缘 */
    private int[] processWatercolor(int[] pixels, int width, int height) {
        // 1. 模糊
        int[] smoothed = multiPassBlur(pixels, width, height, blurRadius + 3, 4);
        // 2. 量化（较少级数产生水彩色块）
        int[] quantized = quantizeColors(smoothed, Math.max(4, quantizeLevels - 1));
        // 3. 降低饱和度（水彩偏淡雅）
        int[] desaturated = adjustSaturation(quantized, 0.85f);
        // 4. 提亮（水彩偏亮）
        int[] brightened = adjustBrightness(desaturated, 1.15f);
        // 5. 边缘用深色但很柔和
        int[] edges = detectEdges(pixels, width, height, edgeThreshold * 1.2);
        int[] softEdges = blurEdgeMask(edges, width, height, 3);
        // 6. 添加纸张纹理感（轻微噪点）
        int[] textured = addPaperTexture(brightened, 8);
        return mergeWithSoftEdge(textured, softEdges, 0.4f);
    }

    /** 像素风 - 像素化+量化+硬边缘 */
    private int[] processPixel(int[] pixels, int width, int height) {
        int pixelSize = Math.max(4, blurRadius);
        int[] result = new int[pixels.length];

        for (int by = 0; by < height; by += pixelSize) {
            for (int bx = 0; bx < width; bx += pixelSize) {
                // 计算块内平均颜色
                int sumR = 0, sumG = 0, sumB = 0, count = 0;
                for (int dy = 0; dy < pixelSize && by + dy < height; dy++) {
                    for (int dx = 0; dx < pixelSize && bx + dx < width; dx++) {
                        int idx = (by + dy) * width + (bx + dx);
                        sumR += (pixels[idx] >> 16) & 0xFF;
                        sumG += (pixels[idx] >> 8) & 0xFF;
                        sumB += pixels[idx] & 0xFF;
                        count++;
                    }
                }
                // 量化平均颜色
                int step = 256 / Math.max(4, quantizeLevels);
                int r = ((sumR / count) / step) * step + step / 2;
                int g = ((sumG / count) / step) * step + step / 2;
                int b = ((sumB / count) / step) * step + step / 2;
                r = Math.max(0, Math.min(255, r));
                g = Math.max(0, Math.min(255, g));
                b = Math.max(0, Math.min(255, b));

                // 填充块
                for (int dy = 0; dy < pixelSize && by + dy < height; dy++) {
                    for (int dx = 0; dx < pixelSize && bx + dx < width; dx++) {
                        result[(by + dy) * width + (bx + dx)] = Color.rgb(r, g, b);
                    }
                }
            }
        }
        return result;
    }

    /** 霓虹灯 - 深色背景+发光边缘+高饱和 */
    private int[] processNeon(int[] pixels, int width, int height) {
        // 1. 检测边缘
        double[] grayArr = toGrayArray(pixels);
        float[] edgeMag = sobelMagnitude(grayArr, width, height);

        // 2. 创建深色背景
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int r = (pixels[i] >> 16) & 0xFF;
            int g = (pixels[i] >> 8) & 0xFF;
            int b = pixels[i] & 0xFF;
            // 暗化背景
            result[i] = Color.rgb(r / 6, g / 6, b / 6);
        }

        // 3. 边缘发光效果
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int idx = y * width + x;
                float mag = edgeMag[idx];
                if (mag > edgeThreshold * 0.5) {
                    // 发光强度
                    float intensity = Math.min(1.0f, (float) (mag / (edgeThreshold * 2)));
                    // 取原色并增强饱和度
                    int r = (pixels[idx] >> 16) & 0xFF;
                    int g = (pixels[idx] >> 8) & 0xFF;
                    int b = pixels[idx] & 0xFF;
                    // 增强饱和度
                    float gray = 0.299f * r + 0.587f * g + 0.114f * b;
                    r = Math.max(0, Math.min(255, (int) (gray + 2.5f * (r - gray))));
                    g = Math.max(0, Math.min(255, (int) (gray + 2.5f * (g - gray))));
                    b = Math.max(0, Math.min(255, (int) (gray + 2.5f * (b - gray))));

                    // 混合发光
                    int bgR = (result[idx] >> 16) & 0xFF;
                    int bgG = (result[idx] >> 8) & 0xFF;
                    int bgB = result[idx] & 0xFF;

                    r = Math.min(255, bgR + (int) (r * intensity * 1.5f));
                    g = Math.min(255, bgG + (int) (g * intensity * 1.5f));
                    b = Math.min(255, bgB + (int) (b * intensity * 1.5f));

                    result[idx] = Color.rgb(r, g, b);
                }
            }
        }

        // 4. 发光扩散（模糊边缘光）
        result = glowBlur(result, width, height, 2);
        return result;
    }

    /** 复古胶片 - 暖色调+暗角+褪色+颗粒感 */
    private int[] processVintage(int[] pixels, int width, int height) {
        int[] result = new int[pixels.length];
        int cx = width / 2, cy = height / 2;
        float maxDist = (float) Math.sqrt(cx * cx + cy * cy);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int idx = y * width + x;
                int r = (pixels[idx] >> 16) & 0xFF;
                int g = (pixels[idx] >> 8) & 0xFF;
                int b = pixels[idx] & 0xFF;

                // 1. 褪色（降低饱和度）
                float gray = 0.299f * r + 0.587f * g + 0.114f * b;
                r = (int) (gray + 0.6f * (r - gray));
                g = (int) (gray + 0.6f * (g - gray));
                b = (int) (gray + 0.6f * (b - gray));

                // 2. 暖色调偏移（加黄减蓝）
                r = Math.min(255, r + 20);
                g = Math.min(255, g + 10);
                b = Math.max(0, b - 15);

                // 3. 轻微提亮中间调
                float lum = (r + g + b) / 765f;
                if (lum > 0.3f && lum < 0.7f) {
                    r = Math.min(255, r + 8);
                    g = Math.min(255, g + 8);
                    b = Math.min(255, b + 8);
                }

                // 4. 暗角效果
                float dist = (float) Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
                float vignette = 1.0f - 0.6f * (dist / maxDist) * (dist / maxDist);
                r = (int) (r * vignette);
                g = (int) (g * vignette);
                b = (int) (b * vignette);

                // 5. 胶片颗粒感
                int noise = (int) (Math.random() * 20) - 10;
                r = Math.max(0, Math.min(255, r + noise));
                g = Math.max(0, Math.min(255, g + noise));
                b = Math.max(0, Math.min(255, b + noise));

                result[idx] = Color.rgb(r, g, b);
            }
        }
        return result;
    }

    // ==================== 基础图像处理 ====================

    private int[] multiPassBlur(int[] pixels, int width, int height, int radius, int passes) {
        int[] current = pixels;
        for (int p = 0; p < passes; p++) {
            current = boxBlur(current, width, height, radius);
        }
        return current;
    }

    private int[] boxBlur(int[] pixels, int width, int height, int radius) {
        if (radius < 1) return pixels.clone();
        int[] temp = new int[pixels.length];
        int[] result = new int[pixels.length];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int sumR = 0, sumG = 0, sumB = 0, count = 0;
                for (int dx = -radius; dx <= radius; dx++) {
                    int nx = x + dx;
                    if (nx >= 0 && nx < width) {
                        int idx = y * width + nx;
                        sumR += (pixels[idx] >> 16) & 0xFF;
                        sumG += (pixels[idx] >> 8) & 0xFF;
                        sumB += pixels[idx] & 0xFF;
                        count++;
                    }
                }
                temp[y * width + x] = Color.rgb(sumR / count, sumG / count, sumB / count);
            }
        }

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int sumR = 0, sumG = 0, sumB = 0, count = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    int ny = y + dy;
                    if (ny >= 0 && ny < height) {
                        int idx = ny * width + x;
                        sumR += (temp[idx] >> 16) & 0xFF;
                        sumG += (temp[idx] >> 8) & 0xFF;
                        sumB += temp[idx] & 0xFF;
                        count++;
                    }
                }
                result[y * width + x] = Color.rgb(sumR / count, sumG / count, sumB / count);
            }
        }
        return result;
    }

    private int[] quantizeColors(int[] pixels, int levels) {
        int[] result = new int[pixels.length];
        int step = 256 / levels;
        for (int i = 0; i < pixels.length; i++) {
            int r = ((pixels[i] >> 16) & 0xFF) / step * step + step / 2;
            int g = ((pixels[i] >> 8) & 0xFF) / step * step + step / 2;
            int b = (pixels[i] & 0xFF) / step * step + step / 2;
            result[i] = Color.rgb(clamp(r), clamp(g), clamp(b));
        }
        return result;
    }

    private int[] detectEdges(int[] pixels, int width, int height, double threshold) {
        double[] gray = toGrayArray(pixels);
        int[] result = new int[pixels.length];
        for (int i = 0; i < result.length; i++) result[i] = 255;
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                double gx = -gray[(y-1)*width+(x-1)] + gray[(y-1)*width+(x+1)]
                        - 2*gray[y*width+(x-1)] + 2*gray[y*width+(x+1)]
                        - gray[(y+1)*width+(x-1)] + gray[(y+1)*width+(x+1)];
                double gy = -gray[(y-1)*width+(x-1)] - 2*gray[(y-1)*width+x] - gray[(y-1)*width+(x+1)]
                        + gray[(y+1)*width+(x-1)] + 2*gray[(y+1)*width+x] + gray[(y+1)*width+(x+1)];
                result[y*width+x] = (Math.sqrt(gx*gx + gy*gy) > threshold) ? 0 : 255;
            }
        }
        return result;
    }

    private float[] sobelMagnitude(double[] gray, int width, int height) {
        float[] mag = new float[gray.length];
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                double gx = -gray[(y-1)*width+(x-1)] + gray[(y-1)*width+(x+1)]
                        - 2*gray[y*width+(x-1)] + 2*gray[y*width+(x+1)]
                        - gray[(y+1)*width+(x-1)] + gray[(y+1)*width+(x+1)];
                double gy = -gray[(y-1)*width+(x-1)] - 2*gray[(y-1)*width+x] - gray[(y-1)*width+(x+1)]
                        + gray[(y+1)*width+(x-1)] + 2*gray[(y+1)*width+x] + gray[(y+1)*width+(x+1)];
                mag[y*width+x] = (float) Math.sqrt(gx*gx + gy*gy);
            }
        }
        return mag;
    }

    private double[] toGrayArray(int[] pixels) {
        double[] gray = new double[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            gray[i] = 0.299 * ((pixels[i] >> 16) & 0xFF) + 0.587 * ((pixels[i] >> 8) & 0xFF) + 0.114 * (pixels[i] & 0xFF);
        }
        return gray;
    }

    private int[] blurEdgeMask(int[] edges, int width, int height, int radius) {
        if (radius < 1) return edges;
        int[] result = new int[edges.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int sum = 0, count = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        int ny = y + dy, nx = x + dx;
                        if (ny >= 0 && ny < height && nx >= 0 && nx < width) {
                            sum += edges[ny * width + nx]; count++;
                        }
                    }
                }
                result[y * width + x] = sum / count;
            }
        }
        return result;
    }

    private int[] dilateEdges(int[] edges, int width, int height, int radius) {
        int[] result = new int[edges.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int minVal = 255;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        int ny = y + dy, nx = x + dx;
                        if (ny >= 0 && ny < height && nx >= 0 && nx < width) {
                            minVal = Math.min(minVal, edges[ny * width + nx]);
                        }
                    }
                }
                result[y * width + x] = minVal;
            }
        }
        return result;
    }

    private int[] mergeWithSoftEdge(int[] colors, int[] softEdges, float minFactor) {
        int[] result = new int[colors.length];
        for (int i = 0; i < colors.length; i++) {
            float f = minFactor + (1.0f - minFactor) * (softEdges[i] / 255.0f);
            result[i] = Color.rgb(
                    clamp((int) (((colors[i] >> 16) & 0xFF) * f)),
                    clamp((int) (((colors[i] >> 8) & 0xFF) * f)),
                    clamp((int) ((colors[i] & 0xFF) * f)));
        }
        return result;
    }

    private int[] mergeWithEdge(int[] colors, int[] edges) {
        int[] result = new int[colors.length];
        for (int i = 0; i < colors.length; i++) {
            float f = edges[i] / 255.0f;
            result[i] = Color.rgb(
                    clamp((int) (((colors[i] >> 16) & 0xFF) * f)),
                    clamp((int) (((colors[i] >> 8) & 0xFF) * f)),
                    clamp((int) ((colors[i] & 0xFF) * f)));
        }
        return result;
    }

    // ==================== 素描专用 ====================

    private int[] toGrayscale(int[] pixels) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int g = (int) (0.299 * ((pixels[i] >> 16) & 0xFF) + 0.587 * ((pixels[i] >> 8) & 0xFF) + 0.114 * (pixels[i] & 0xFF));
            result[i] = Color.rgb(g, g, g);
        }
        return result;
    }

    private int[] invertColors(int[] pixels) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            result[i] = Color.rgb(255 - ((pixels[i] >> 16) & 0xFF), 255 - ((pixels[i] >> 8) & 0xFF), 255 - (pixels[i] & 0xFF));
        }
        return result;
    }

    private int[] colorDodgeBlend(int[] base, int[] blend) {
        int[] result = new int[base.length];
        for (int i = 0; i < base.length; i++) {
            result[i] = Color.rgb(
                    colorDodgeVal((base[i] >> 16) & 0xFF, (blend[i] >> 16) & 0xFF),
                    colorDodgeVal((base[i] >> 8) & 0xFF, (blend[i] >> 8) & 0xFF),
                    colorDodgeVal(base[i] & 0xFF, blend[i] & 0xFF));
        }
        return result;
    }

    private int colorDodgeVal(int base, int blend) {
        if (blend == 255) return 255;
        return clamp(base * 256 / (256 - blend));
    }

    // ==================== 色彩调整 ====================

    private int[] adjustContrast(int[] pixels, float factor) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            result[i] = Color.rgb(
                    clamp((int) ((((pixels[i] >> 16) & 0xFF) / 255.0f - 0.5f) * factor + 0.5f) * 255),
                    clamp((int) ((((pixels[i] >> 8) & 0xFF) / 255.0f - 0.5f) * factor + 0.5f) * 255),
                    clamp((int) (((pixels[i] & 0xFF) / 255.0f - 0.5f) * factor + 0.5f) * 255));
        }
        return result;
    }

    private int[] adjustSaturation(int[] pixels, float factor) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int r = (pixels[i] >> 16) & 0xFF, g = (pixels[i] >> 8) & 0xFF, b = pixels[i] & 0xFF;
            float gray = 0.299f * r + 0.587f * g + 0.114f * b;
            result[i] = Color.rgb(clamp((int)(gray + factor*(r-gray))), clamp((int)(gray + factor*(g-gray))), clamp((int)(gray + factor*(b-gray))));
        }
        return result;
    }

    private int[] adjustBrightness(int[] pixels, float factor) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            result[i] = Color.rgb(
                    clamp((int)(((pixels[i] >> 16) & 0xFF) * factor)),
                    clamp((int)(((pixels[i] >> 8) & 0xFF) * factor)),
                    clamp((int)((pixels[i] & 0xFF) * factor)));
        }
        return result;
    }

    /** 纸张纹理（轻微随机偏移） */
    private int[] addPaperTexture(int[] pixels, int strength) {
        int[] result = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int noise = (int)(Math.random() * strength * 2) - strength;
            result[i] = Color.rgb(
                    clamp(((pixels[i] >> 16) & 0xFF) + noise),
                    clamp(((pixels[i] >> 8) & 0xFF) + noise),
                    clamp((pixels[i] & 0xFF) + noise));
        }
        return result;
    }

    /** 霓虹发光模糊 */
    private int[] glowBlur(int[] pixels, int width, int height, int radius) {
        int[] result = new int[pixels.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int sumR = 0, sumG = 0, sumB = 0, count = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        int ny = y + dy, nx = x + dx;
                        if (ny >= 0 && ny < height && nx >= 0 && nx < width) {
                            int idx = ny * width + nx;
                            sumR += (pixels[idx] >> 16) & 0xFF;
                            sumG += (pixels[idx] >> 8) & 0xFF;
                            sumB += pixels[idx] & 0xFF;
                            count++;
                        }
                    }
                }
                // 取最大值保留发光
                int origR = (pixels[y * width + x] >> 16) & 0xFF;
                int origG = (pixels[y * width + x] >> 8) & 0xFF;
                int origB = pixels[y * width + x] & 0xFF;
                int avgR = sumR / count, avgG = sumG / count, avgB = sumB / count;
                result[y * width + x] = Color.rgb(Math.max(origR, avgR), Math.max(origG, avgG), Math.max(origB, avgB));
            }
        }
        return result;
    }

    // ==================== 工具 ====================

    private int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private Bitmap createBitmap(int[] pixels, int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    public void setBlurRadius(int radius) { this.blurRadius = radius; }
    public void setQuantizeLevels(int levels) { this.quantizeLevels = levels; }
    public void setEdgeThreshold(double threshold) { this.edgeThreshold = threshold; }
    public void setEffectMode(int mode) { this.effectMode = mode; }
}
