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

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.mindspore.superresolution.R;

/**
 * Compare Dialog
 * 显示原图和增强图的对比
 */
public class CompareDialog extends Dialog implements View.OnClickListener {
    private Bitmap originalBitmap;
    private Bitmap resultBitmap;
    private ImageView imageView;
    private TextView tvLabel;
    private Button btnSwitch;
    private boolean showingOriginal = true;

    public CompareDialog(Context context, Bitmap original, Bitmap result) {
        super(context);
        this.originalBitmap = original;
        this.resultBitmap = result;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_compare);

        imageView = findViewById(R.id.img_compare);
        tvLabel = findViewById(R.id.tv_label);
        btnSwitch = findViewById(R.id.btn_switch);

        btnSwitch.setOnClickListener(this);
        findViewById(R.id.btn_close).setOnClickListener(v -> dismiss());

        // 初始显示原图
        showOriginal();
    }

    @Override
    public void onClick(View v) {
        if (v.getId() == R.id.btn_switch) {
            if (showingOriginal) {
                showResult();
            } else {
                showOriginal();
            }
        }
    }

    private void showOriginal() {
        imageView.setImageBitmap(originalBitmap);
        tvLabel.setText("原图");
        btnSwitch.setText("查看增强图");
        showingOriginal = true;
    }

    private void showResult() {
        imageView.setImageBitmap(resultBitmap);
        tvLabel.setText("增强图");
        btnSwitch.setText("查看原图");
        showingOriginal = false;
    }

    @Override
    protected void onStop() {
        super.onStop();
        // 不在这里回收bitmap,因为它们还在Activity中使用
    }
}
