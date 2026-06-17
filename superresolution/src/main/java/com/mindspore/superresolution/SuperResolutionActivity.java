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

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;

import com.alibaba.android.arouter.facade.annotation.Route;
import com.alibaba.android.arouter.launcher.ARouter;
import com.mindspore.superresolution.R;

import java.io.File;
import java.io.InputStream;

/**
 * Super Resolution Activity
 * 图像超分辨率增强功能
 */
@Route(path = "/superresolution/SuperResolutionActivity")
public class SuperResolutionActivity extends AppCompatActivity implements View.OnClickListener {
    private static final String TAG = "SuperResolutionActivity";
    private static final int RC_CHOOSE_PHOTO = 1;
    private static final int RC_CHOOSE_CAMERA = 2;

    private ImageView imgOriginal;
    private ImageView imgResult;
    private TextView tvOriginalPlaceholder;
    private TextView tvResultPlaceholder;
    private TextView tvPerformanceInfo;
    private ProgressBar progressBar;
    private Button btnExecute;
    private Button btnCompare;
    private FrameLayout originalImageContainer;
    private FrameLayout resultImageContainer;

    private Uri imageUri;
    private Bitmap originalBitmap;
    private Bitmap resultBitmap;
    private SuperResolutionExecutor executor;
    private boolean isProcessing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ARouter.getInstance().inject(this);
        setContentView(R.layout.activity_super_resolution);
        initViews();
        initModel();
    }

    private void initViews() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        imgOriginal = findViewById(R.id.img_original);
        imgResult = findViewById(R.id.img_result);
        tvOriginalPlaceholder = findViewById(R.id.tv_original_placeholder);
        tvResultPlaceholder = findViewById(R.id.tv_result_placeholder);
        tvPerformanceInfo = findViewById(R.id.tv_performance_info);
        progressBar = findViewById(R.id.progress_bar);
        btnExecute = findViewById(R.id.btn_execute);
        btnCompare = findViewById(R.id.btn_compare);
        originalImageContainer = findViewById(R.id.original_image_container);
        resultImageContainer = findViewById(R.id.result_image_container);

        findViewById(R.id.btn_select_photo).setOnClickListener(this);
        findViewById(R.id.btn_take_photo).setOnClickListener(this);
        btnExecute.setOnClickListener(this);
        btnCompare.setOnClickListener(this);
    }

    private void initModel() {
        executor = new SuperResolutionExecutor(this);
        boolean loaded = executor.loadModel();
        if (!loaded) {
            Toast.makeText(this, "模型加载失败", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "Failed to load super resolution model");
        }
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btn_select_photo) {
            openGallery();
        } else if (id == R.id.btn_take_photo) {
            openCamera();
        } else if (id == R.id.btn_execute) {
            executeSuperResolution();
        } else if (id == R.id.btn_compare) {
            showComparison();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, null);
        intent.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        startActivityForResult(intent, RC_CHOOSE_PHOTO);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        File photoDir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
        if (photoDir != null && !photoDir.exists()) {
            photoDir.mkdirs();
        }
        String tempPhotoPath = new File(photoDir, "photo.jpeg").getAbsolutePath();
        imageUri = FileProvider.getUriForFile(this, getApplicationContext().getPackageName() + ".fileprovider", new File(tempPhotoPath));
        intent.putExtra(MediaStore.EXTRA_OUTPUT, imageUri);
        startActivityForResult(intent, RC_CHOOSE_CAMERA);
    }

    private void executeSuperResolution() {
        if (originalBitmap == null) {
            Toast.makeText(this, R.string.select_image_first, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!executor.isModelLoaded()) {
            Toast.makeText(this, R.string.model_not_loaded, Toast.LENGTH_SHORT).show();
            return;
        }

        if (isProcessing) {
            Toast.makeText(this, "正在处理中", Toast.LENGTH_SHORT).show();
            return;
        }

        isProcessing = true;
        progressBar.setVisibility(View.VISIBLE);
        btnExecute.setEnabled(false);

        new Thread(() -> {
            try {
                long startTime = System.currentTimeMillis();
                Bitmap enhanced = executor.execute(originalBitmap);
                long endTime = System.currentTimeMillis();
                long executionTime = endTime - startTime;

                runOnUiThread(() -> {
                    isProcessing = false;
                    progressBar.setVisibility(View.GONE);
                    btnExecute.setEnabled(true);

                    if (enhanced != null) {
                        resultBitmap = enhanced;
                        imgResult.setImageBitmap(enhanced);
                        tvResultPlaceholder.setVisibility(View.GONE);
                        imgResult.setVisibility(View.VISIBLE);
                        btnCompare.setVisibility(View.VISIBLE);

                        // 显示性能信息
                        String info = String.format("执行时间: %d ms\n输入尺寸: %d x %d\n输出尺寸: %d x %d\n模型: 超分辨率模型(量化版)",
                                executionTime,
                                originalBitmap.getWidth(), originalBitmap.getHeight(),
                                enhanced.getWidth(), enhanced.getHeight());
                        tvPerformanceInfo.setText(info);
                        tvPerformanceInfo.setVisibility(View.VISIBLE);

                        Toast.makeText(this, R.string.process_complete, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, R.string.process_failed, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error executing super resolution: " + e.getMessage());
                runOnUiThread(() -> {
                    isProcessing = false;
                    progressBar.setVisibility(View.GONE);
                    btnExecute.setEnabled(true);
                    Toast.makeText(this, "处理失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void showComparison() {
        if (originalBitmap == null || resultBitmap == null) {
            Toast.makeText(this, "请先执行超分辨率处理", Toast.LENGTH_SHORT).show();
            return;
        }

        // 创建对比对话框
        CompareDialog dialog = new CompareDialog(this, originalBitmap, resultBitmap);
        dialog.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK) {
            if (requestCode == RC_CHOOSE_PHOTO) {
                if (data != null && data.getData() != null) {
                    imageUri = data.getData();
                    loadImageFromUri(imageUri);
                }
            } else if (requestCode == RC_CHOOSE_CAMERA) {
                loadImageFromUri(imageUri);
            }
        }
    }

    private void loadImageFromUri(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (bitmap != null) {
                originalBitmap = bitmap;
                imgOriginal.setImageBitmap(bitmap);
                tvOriginalPlaceholder.setVisibility(View.GONE);
                imgOriginal.setVisibility(View.VISIBLE);
                btnExecute.setEnabled(true);

                // 重置结果
                if (resultBitmap != null) {
                    resultBitmap.recycle();
                    resultBitmap = null;
                }
                imgResult.setVisibility(View.GONE);
                tvResultPlaceholder.setVisibility(View.VISIBLE);
                btnCompare.setVisibility(View.GONE);
                tvPerformanceInfo.setVisibility(View.GONE);
            } else {
                Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading image: " + e.getMessage());
            Toast.makeText(this, "图片加载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.release();
        }
        if (originalBitmap != null && !originalBitmap.isRecycled()) {
            originalBitmap.recycle();
        }
        if (resultBitmap != null && !resultBitmap.isRecycled()) {
            resultBitmap.recycle();
        }
    }
}
