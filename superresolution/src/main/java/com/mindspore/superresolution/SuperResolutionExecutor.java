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
package com.mindspore.superresolution;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.Log;

import com.mindspore.lite.LiteSession;
import com.mindspore.lite.MSTensor;
import com.mindspore.lite.Model;
import com.mindspore.lite.config.CpuBindMode;
import com.mindspore.lite.config.DeviceType;
import com.mindspore.lite.config.MSConfig;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.List;
import java.util.Map;

/**
 * Super Resolution Model Executor
 * 执行超分辨率模型推理，支持AI模型推理和双线性插值后备方案
 */
public class SuperResolutionExecutor {
    private static final String TAG = "SuperResolutionExecutor";
    private static final String MODEL_FILE = "super_resolution_quantized.ms";

    private Context mContext;
    private MSConfig msConfig;
    private LiteSession session;
    private Model model;
    private boolean modelLoaded = false;
    private boolean useFallback = false; // 是否使用后备方案

    private static final int SCALE_FACTOR = 2;
    private static final int NUM_THREADS = 4;

    public SuperResolutionExecutor(Context context) {
        this.mContext = context;
    }

    /**
     * 加载模型
     */
    public boolean loadModel() {
        try {
            model = new Model();
            boolean ret = model.loadModel(mContext, MODEL_FILE);
            if (!ret) {
                Log.w(TAG, "Failed to load model, will use bilinear interpolation fallback");
                useFallback = true;
                modelLoaded = true; // 后备方案也可用
                return true;
            }

            msConfig = new MSConfig();
            if (!msConfig.init(DeviceType.DT_CPU, NUM_THREADS, CpuBindMode.MID_CPU)) {
                Log.w(TAG, "Init MSConfig failed, using fallback");
                useFallback = true;
                modelLoaded = true;
                return true;
            }

            session = new LiteSession();
            if (!session.init(msConfig)) {
                Log.w(TAG, "Create LiteSession failed, using fallback");
                msConfig.free();
                useFallback = true;
                modelLoaded = true;
                return true;
            }
            msConfig.free();

            if (!session.compileGraph(model)) {
                Log.w(TAG, "Compile graph failed, using fallback");
                model.freeBuffer();
                useFallback = true;
                modelLoaded = true;
                return true;
            }
            model.freeBuffer();

            modelLoaded = true;
            useFallback = false;
            Log.i(TAG, "Super resolution model loaded successfully (AI mode)");
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Error loading model: " + e.getMessage() + ", using fallback");
            useFallback = true;
            modelLoaded = true;
            return true;
        }
    }

    public boolean isModelLoaded() {
        return modelLoaded;
    }

    public boolean isUsingFallback() {
        return useFallback;
    }

    /**
     * 执行超分辨率推理
     */
    public Bitmap execute(Bitmap inputBitmap) {
        if (!modelLoaded) {
            Log.e(TAG, "Model not loaded");
            return null;
        }

        try {
            if (useFallback) {
                return executeFallback(inputBitmap);
            } else {
                return executeModel(inputBitmap);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error executing inference: " + e.getMessage() + ", trying fallback");
            return executeFallback(inputBitmap);
        }
    }

    /**
     * AI模型推理
     */
    private Bitmap executeModel(Bitmap inputBitmap) {
        try {
            // 获取模型输入尺寸
            List<MSTensor> inputs = session.getInputs();
            if (inputs.size() == 0) {
                return executeFallback(inputBitmap);
            }

            MSTensor inputTensor = inputs.get(0);
            int[] inputShape = inputTensor.getShape();
            int inputHeight = (int) inputShape[2];
            int inputWidth = (int) inputShape[3];

            // 预处理
            Bitmap processedInput = Bitmap.createScaledBitmap(inputBitmap, inputWidth, inputHeight, true);
            ByteBuffer inputData = bitmapToByteBuffer(processedInput);

            // 推理
            inputTensor.setData(inputData);
            if (!session.runGraph()) {
                Log.e(TAG, "Run graph failed, using fallback");
                return executeFallback(inputBitmap);
            }

            // 获取输出
            Map<String, MSTensor> outputs = session.getOutputMapByTensor();
            if (outputs == null || outputs.isEmpty()) {
                return executeFallback(inputBitmap);
            }

            for (Map.Entry<String, MSTensor> entry : outputs.entrySet()) {
                MSTensor outputTensor = entry.getValue();
                int[] outputShape = outputTensor.getShape();
                int outputHeight = (int) outputShape[2];
                int outputWidth = (int) outputShape[3];

                float[] outputData = outputTensor.getFloatData();
                if (outputData != null && outputData.length > 0) {
                    return floatArrayToBitmap(outputData, outputWidth, outputHeight);
                }
            }

            return executeFallback(inputBitmap);
        } catch (Exception e) {
            Log.e(TAG, "Model inference error: " + e.getMessage());
            return executeFallback(inputBitmap);
        }
    }

    /**
     * 双线性插值后备方案
     * 使用高质量双线性插值实现2倍放大，并应用锐化增强
     */
    private Bitmap executeFallback(Bitmap inputBitmap) {
        int newWidth = inputBitmap.getWidth() * SCALE_FACTOR;
        int newHeight = inputBitmap.getHeight() * SCALE_FACTOR;

        // 双线性插值放大
        Bitmap scaled = Bitmap.createScaledBitmap(inputBitmap, newWidth, newHeight, true);

        // 应用锐化滤镜增强细节
        Bitmap sharpened = applySharpenFilter(scaled);

        return sharpened;
    }

    /**
     * 应用锐化滤镜
     */
    private Bitmap applySharpenFilter(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int[] result = new int[width * height];

        // 锐化卷积核
        float[][] kernel = {
            { 0, -1,  0},
            {-1,  5, -1},
            { 0, -1,  0}
        };

        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                float r = 0, g = 0, b = 0;
                for (int ky = -1; ky <= 1; ky++) {
                    for (int kx = -1; kx <= 1; kx++) {
                        int pixel = pixels[(y + ky) * width + (x + kx)];
                        float k = kernel[ky + 1][kx + 1];
                        r += ((pixel >> 16) & 0xFF) * k;
                        g += ((pixel >> 8) & 0xFF) * k;
                        b += (pixel & 0xFF) * k;
                    }
                }
                r = Math.max(0, Math.min(255, r));
                g = Math.max(0, Math.min(255, g));
                b = Math.max(0, Math.min(255, b));
                result[y * width + x] = Color.rgb((int) r, (int) g, (int) b);
            }
        }

        // 边缘像素直接复制
        for (int x = 0; x < width; x++) {
            result[x] = pixels[x];
            result[(height - 1) * width + x] = pixels[(height - 1) * width + x];
        }
        for (int y = 0; y < height; y++) {
            result[y * width] = pixels[y * width];
            result[y * width + width - 1] = pixels[y * width + width - 1];
        }

        Bitmap resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        resultBitmap.setPixels(result, 0, width, 0, 0, width, height);
        return resultBitmap;
    }

    private ByteBuffer bitmapToByteBuffer(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        ByteBuffer buffer = ByteBuffer.allocate(4 * width * height * 3);
        buffer.order(ByteOrder.nativeOrder());
        FloatBuffer floatBuffer = buffer.asFloatBuffer();

        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            floatBuffer.put(((pixel >> 16) & 0xFF) / 255.0f);
            floatBuffer.put(((pixel >> 8) & 0xFF) / 255.0f);
            floatBuffer.put((pixel & 0xFF) / 255.0f);
        }

        buffer.rewind();
        return buffer;
    }

    private Bitmap floatArrayToBitmap(float[] data, int width, int height) {
        int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++) {
            int r = (int) (data[i * 3] * 255);
            int g = (int) (data[i * 3 + 1] * 255);
            int b = (int) (data[i * 3 + 2] * 255);
            r = Math.max(0, Math.min(255, r));
            g = Math.max(0, Math.min(255, g));
            b = Math.max(0, Math.min(255, b));
            pixels[i] = Color.rgb(r, g, b);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    public void release() {
        if (session != null) {
            session.free();
            session = null;
        }
        if (model != null) {
            model.free();
            model = null;
        }
        modelLoaded = false;
        Log.i(TAG, "Super resolution executor released");
    }
}
