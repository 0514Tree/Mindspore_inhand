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

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;

import com.alibaba.android.arouter.facade.annotation.Route;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

@Route(path = "/cartoon/CartoonActivity")
public class CartoonActivity extends AppCompatActivity implements View.OnClickListener {

    private static final String TAG = "CartoonActivity";
    private static final int REQUEST_GALLERY = 1001;
    private static final int REQUEST_CAMERA = 1002;
    private static final int REQUEST_PERMISSION = 1003;

    private ImageView ivOriginal;
    private ImageView ivResult;
    private View btnCompare;
    private TextView tvPerfInfo;
    private Spinner spinnerStyle;
    private SeekBar seekbarEdge;
    private SeekBar seekbarColor;

    private Bitmap originalBitmap;
    private Bitmap resultBitmap;
    private CartoonEffectExecutor executor;

    private Uri cameraImageUri;
    private int currentStyle = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cartoon);

        initViews();
        executor = new CartoonEffectExecutor();
        checkPermissions();
    }

    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= 23) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                    || ActivityCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    || ActivityCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{
                                Manifest.permission.CAMERA,
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                        }, REQUEST_PERMISSION);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSION) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (!allGranted) {
                Toast.makeText(this, "需要相机和存储权限才能使用此功能", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void initViews() {
        ivOriginal = findViewById(R.id.iv_original);
        ivResult = findViewById(R.id.iv_result);
        btnCompare = findViewById(R.id.btn_compare);
        tvPerfInfo = findViewById(R.id.tv_perf_info);
        spinnerStyle = findViewById(R.id.spinner_style);
        seekbarEdge = findViewById(R.id.seekbar_edge);
        seekbarColor = findViewById(R.id.seekbar_color);

        findViewById(R.id.btn_gallery).setOnClickListener(this);
        findViewById(R.id.btn_camera).setOnClickListener(this);
        findViewById(R.id.btn_execute).setOnClickListener(this);
        btnCompare.setOnClickListener(this);

        spinnerStyle.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                currentStyle = position;
                applyStylePreset(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void applyStylePreset(int style) {
        switch (style) {
            case 0: // 经典卡通
                seekbarEdge.setProgress(40);
                seekbarColor.setProgress(8);
                break;
            case 1: // 漫画风格
                seekbarEdge.setProgress(25);
                seekbarColor.setProgress(6);
                break;
            case 2: // 素描风格
                seekbarEdge.setProgress(15);
                seekbarColor.setProgress(24);
                break;
            case 3: // 彩色画
                seekbarEdge.setProgress(60);
                seekbarColor.setProgress(5);
                break;
            case 4: // 水彩画
                seekbarEdge.setProgress(50);
                seekbarColor.setProgress(6);
                break;
            case 5: // 像素风
                seekbarEdge.setProgress(30);
                seekbarColor.setProgress(8);
                break;
            case 6: // 霓虹灯
                seekbarEdge.setProgress(30);
                seekbarColor.setProgress(10);
                break;
            case 7: // 复古胶片
                seekbarEdge.setProgress(40);
                seekbarColor.setProgress(12);
                break;
        }
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btn_gallery) {
            openGallery();
        } else if (id == R.id.btn_camera) {
            openCamera();
        } else if (id == R.id.btn_execute) {
            executeCartoon();
        } else if (id == R.id.btn_compare) {
            showCompareDialog();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_GALLERY);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            File photoFile = null;
            try {
                File dir = new File(getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES), "cartoon_camera");
                if (!dir.exists()) dir.mkdirs();
                photoFile = new File(dir, "photo_" + System.currentTimeMillis() + ".jpg");
            } catch (Exception e) {
                Log.e(TAG, "Create photo file failed: " + e.getMessage());
                return;
            }

            if (photoFile != null) {
                cameraImageUri = FileProvider.getUriForFile(this,
                        "com.mindspore.himindspore.fileprovider", photoFile);
                intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                startActivityForResult(intent, REQUEST_CAMERA);
            }
        } else {
            Toast.makeText(this, "没有可用的相机应用", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;

        try {
            Bitmap bitmap = null;
            if (requestCode == REQUEST_GALLERY && data != null) {
                Uri uri = data.getData();
                InputStream is = getContentResolver().openInputStream(uri);
                bitmap = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
            } else if (requestCode == REQUEST_CAMERA && cameraImageUri != null) {
                InputStream is = getContentResolver().openInputStream(cameraImageUri);
                bitmap = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
            }

            if (bitmap != null) {
                originalBitmap = bitmap;
                ivOriginal.setImageBitmap(bitmap);
                if (resultBitmap != null) {
                    resultBitmap.recycle();
                    resultBitmap = null;
                }
                ivResult.setImageBitmap(null);
                btnCompare.setVisibility(View.GONE);
                tvPerfInfo.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading image: " + e.getMessage());
            Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void executeCartoon() {
        if (originalBitmap == null) {
            Toast.makeText(this, R.string.cartoon_select_image_first, Toast.LENGTH_SHORT).show();
            return;
        }

        final int edgeThreshold = seekbarEdge.getProgress();
        int colorLevelsTemp = seekbarColor.getProgress();
        if (colorLevelsTemp < 2) colorLevelsTemp = 2;
        final int colorLevels = colorLevelsTemp;

        executor.setEdgeThreshold(edgeThreshold);
        executor.setQuantizeLevels(colorLevels);

        // 根据风格设置参数
        switch (currentStyle) {
            case 0: // 经典卡通
                executor.setBlurRadius(8);
                executor.setEffectMode(CartoonEffectExecutor.MODE_CARTOON);
                break;
            case 1: // 漫画风格
                executor.setBlurRadius(12);
                executor.setEffectMode(CartoonEffectExecutor.MODE_COMIC);
                break;
            case 2: // 素描风格
                executor.setBlurRadius(4);
                executor.setEffectMode(CartoonEffectExecutor.MODE_SKETCH);
                break;
            case 3: // 彩色画
                executor.setBlurRadius(15);
                executor.setEffectMode(CartoonEffectExecutor.MODE_PAINTING);
                break;
            case 4: // 水彩画
                executor.setBlurRadius(10);
                executor.setEffectMode(CartoonEffectExecutor.MODE_WATERCOLOR);
                break;
            case 5: // 像素风
                executor.setBlurRadius(8);
                executor.setEffectMode(CartoonEffectExecutor.MODE_PIXEL);
                break;
            case 6: // 霓虹灯
                executor.setBlurRadius(6);
                executor.setEffectMode(CartoonEffectExecutor.MODE_NEON);
                break;
            case 7: // 复古胶片
                executor.setBlurRadius(8);
                executor.setEffectMode(CartoonEffectExecutor.MODE_VINTAGE);
                break;
        }

        findViewById(R.id.btn_execute).setEnabled(false);
        ((TextView) findViewById(R.id.btn_execute)).setText(R.string.cartoon_processing);

        new Thread(() -> {
            long startTime = System.currentTimeMillis();
            Bitmap result = executor.execute(originalBitmap);
            long totalTime = System.currentTimeMillis() - startTime;

            if (result != null) {
                resultBitmap = result;
                runOnUiThread(() -> {
                    ivResult.setImageBitmap(resultBitmap);
                    btnCompare.setVisibility(View.VISIBLE);
                    tvPerfInfo.setVisibility(View.VISIBLE);
                    tvPerfInfo.setText("处理耗时: " + totalTime + "ms | 风格: " +
                            getResources().getStringArray(R.array.cartoon_styles)[currentStyle] +
                            " | 边缘阈值: " + edgeThreshold + " | 色彩级数: " + colorLevels);
                    findViewById(R.id.btn_execute).setEnabled(true);
                    ((TextView) findViewById(R.id.btn_execute)).setText("开始卡通化");
                    Log.i(TAG, "Cartoon effect completed in " + totalTime + "ms, style=" + currentStyle);
                });
            } else {
                runOnUiThread(() -> {
                    Toast.makeText(this, "处理失败", Toast.LENGTH_SHORT).show();
                    findViewById(R.id.btn_execute).setEnabled(true);
                    ((TextView) findViewById(R.id.btn_execute)).setText("开始卡通化");
                    Log.e(TAG, "Cartoon effect failed");
                });
            }
        }).start();
    }

    private void showCompareDialog() {
        if (originalBitmap == null || resultBitmap == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_compare, null);
        ImageView ivCompareOriginal = dialogView.findViewById(R.id.iv_compare_original);
        ImageView ivCompareResult = dialogView.findViewById(R.id.iv_compare_result);
        ivCompareOriginal.setImageBitmap(originalBitmap);
        ivCompareResult.setImageBitmap(resultBitmap);
        builder.setView(dialogView);
        builder.setTitle("效果对比");
        builder.setPositiveButton("保存结果", (dialog, which) -> saveResult());
        builder.setNegativeButton("关闭", null);
        builder.show();
    }

    private void saveResult() {
        if (resultBitmap == null) return;
        try {
            String filename = "cartoon_" + System.currentTimeMillis() + ".jpg";
            File file = new File(getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES), filename);
            FileOutputStream fos = new FileOutputStream(file);
            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos);
            fos.close();

            Intent mediaScanIntent = new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE);
            mediaScanIntent.setData(Uri.fromFile(file));
            sendBroadcast(mediaScanIntent);

            Toast.makeText(this, R.string.cartoon_save_success, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Save failed: " + e.getMessage());
            Toast.makeText(this, R.string.cartoon_save_fail, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (originalBitmap != null && !originalBitmap.isRecycled()) {
            originalBitmap.recycle();
        }
        if (resultBitmap != null && !resultBitmap.isRecycled()) {
            resultBitmap.recycle();
        }
    }
}
