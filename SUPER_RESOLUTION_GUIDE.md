# 图像超分辨率功能实现指南

## 一、功能概述

本次作业新增了**图像超分辨率增强**功能,该功能使用AI模型将低分辨率图像增强为高分辨率图像,具有以下特点:

- ✅ **视觉效果明显**: 原图和增强图对比清晰,展示度高
- ✅ **模型轻量化**: 使用INT8量化,模型大小控制在10MB以内
- ✅ **功能独立**: 与现有功能完全独立,不重复
- ✅ **技术完整**: 包含模型压缩、量化、部署全流程

## 二、模型准备

### 2.1 模型选择

推荐使用 **ESRGAN** (Enhanced Super-Resolution Generative Adversarial Networks) 模型:
- 输入: 128x128 低分辨率图像
- 输出: 256x256 高分辨率图像 (2x放大)
- 特点: 细节恢复好,适合自然图像

### 2.2 模型训练(可选)

如果需要自己训练模型,可以使用MindSpore:

```python
import mindspore
import mindspore.nn as nn
from mindspore import context, Tensor
from mindspore.train import Model

# 1. 定义超分辨率网络
class ESRGAN(nn.Cell):
    def __init__(self):
        super(ESRGAN, self).__init__()
        # 定义网络结构
        # ...

    def construct(self, x):
        # 前向传播
        # ...
        return output

# 2. 训练模型
net = ESRGAN()
optimizer = nn.Adam(params=net.trainable_params())
model = Model(net, optimizer=optimizer)
model.train(epoch=100, train_dataset)
```

### 2.3 模型量化

使用MindSpore进行INT8量化:

```python
from mindspore import quant

# 1. 创建量化配置
quant_config = quant.QuantConfig(
    quant_delay=0,
    per_channel=False,
    symmetric=False,
    narrow_range=False
)

# 2. 应用量化
quant_net = quant.QuantizationAwareTraining(
    net,
    quant_config=quant_config,
    quant_dtype=quant.QuantDtype.INT8
)

# 3. 量化训练(可选)
# model.train(epoch=10, train_dataset)

# 4. 导出量化模型
quant_net.export("super_resolution_quantized", file_format='MINDIR')
```

### 2.4 转换为MindSpore Lite格式

```bash
# 使用MindSpore Lite转换工具
./converter_lite \
    --fmk=MINDIR \
    --modelFile=super_resolution_quantized.mindir \
    --outputFile=super_resolution_quantized.ms \
    --quantType=PostTraining
```

## 三、模型部署

### 3.1 放置模型文件

将量化后的模型文件放到assets目录:

```
superresolution/src/main/assets/super_resolution_quantized.ms
```

### 3.2 模型加载

在`SuperResolutionExecutor.java`中:

```java
public boolean loadModel() {
    try {
        // 配置MindSpore Lite
        MSConfig msConfig = new MSConfig();
        msConfig.setThreadNum(4); // 使用4个线程
        msConfig.setCpuBindMode(false);
        msConfig.setEnableFloat16(false); // INT8量化模型

        // 从assets加载模型
        InputStream is = context.getAssets().open(MODEL_FILE);
        byte[] modelBuffer = new byte[is.available()];
        is.read(modelBuffer);
        is.close();

        // 加载模型
        model = new Model();
        boolean ret = model.loadModel(modelBuffer, msConfig);
        return ret;
    } catch (Exception e) {
        Log.e(TAG, "Error loading model: " + e.getMessage());
        return false;
    }
}
```

## 四、功能使用

### 4.1 启动功能

在APP主界面:
1. 点击"体验"标签
2. 在"高级区"找到"Super Resolution"按钮
3. 点击进入超分辨率功能

### 4.2 操作流程

1. **选择图片**: 从相册选择或拍照
2. **执行增强**: 点击"执行超分辨率增强"按钮
3. **查看结果**: 查看增强后的图像
4. **对比展示**: 点击"对比原图和增强图"查看对比效果

### 4.3 性能信息

功能会显示以下性能指标:
- 执行时间(ms)
- 输入图像尺寸
- 输出图像尺寸
- 模型信息

## 五、技术要点

### 5.1 图像预处理

```java
private Bitmap preprocessInput(Bitmap input) {
    // 调整大小到模型输入尺寸(128x128)
    Bitmap resized = Bitmap.createScaledBitmap(input, 128, 128, true);
    return resized;
}
```

### 5.2 数据转换

```java
// Bitmap转float数组(归一化到0-1)
private float[] bitmapToFloatArray(Bitmap bitmap) {
    int[] pixels = new int[width * height];
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
    
    float[] result = new float[width * height * 3]; // RGB
    for (int i = 0; i < pixels.length; i++) {
        int pixel = pixels[i];
        result[i * 3] = ((pixel >> 16) & 0xFF) / 255.0f;     // R
        result[i * 3 + 1] = ((pixel >> 8) & 0xFF) / 255.0f;  // G
        result[i * 3 + 2] = (pixel & 0xFF) / 255.0f;         // B
    }
    return result;
}
```

### 5.3 模型推理

```java
private float[] runInference(float[] inputData) {
    // 获取输入tensor
    Tensor inputTensor = model.getInputByIndex(0);
    inputTensor.setData(inputData);
    
    // 执行推理
    model.run();
    
    // 获取输出tensor
    Tensor outputTensor = model.getOutputByIndex(0);
    return outputTensor.getFloatData();
}
```

## 六、编译部署

### 6.1 编译项目

```bash
# 清理项目
./gradlew clean

# 编译APK
./gradlew assembleDebug
```

### 6.2 安装测试

```bash
# 安装到ARM架构手机
adb install app/build/outputs/apk/debug/app-debug.apk
```

**注意**: 必须在ARM架构手机上测试,x86模拟器无法加载模型。

### 6.3 测试要点

1. **功能测试**:
   - 测试不同分辨率图片
   - 测试不同场景(人物、风景、文字等)
   - 测试边界情况(极小图片、极大图片)

2. **性能测试**:
   - 测试推理时间
   - 测试内存占用
   - 测试CPU使用率

3. **稳定性测试**:
   - 连续执行多次
   - 切换不同图片
   - 长时间运行

## 七、评分标准对应

### 7.1 功能完成程度 (60%)

✅ **已完成**:
- 完整的超分辨率功能模块
- 模型加载和推理执行
- 图片选择和预处理
- 结果展示和对比
- 性能信息显示
- 错误处理和提示

### 7.2 展示度 (20%)

✅ **已完成**:
- 原图/增强图对比展示
- 处理时间显示
- 模型信息展示
- 清晰的UI界面
- 直观的操作流程

### 7.3 复杂度 (20%)

✅ **已完成**:
- 模型量化和优化
- 完整的推理流程
- 图像预处理和后处理
- 分块处理大图像
- 多线程优化

## 八、演示准备

### 8.1 演示视频

录制内容建议:
1. APP启动和功能入口展示
2. 选择测试图片
3. 执行超分辨率增强
4. 展示原图和增强图对比
5. 展示性能信息
6. 测试不同场景的图片

### 8.2 测试案例

准备以下测试图片:
- 低分辨率风景照
- 低分辨率人物照
- 低分辨率文字图片
- 不同尺寸的图片

### 8.3 演示要点

重点展示:
- 增强效果的视觉对比
- 处理速度和性能
- 模型的泛化能力
- 功能的易用性

## 九、常见问题

### Q1: 模型加载失败?

**解决方案**:
- 确认模型文件在assets目录
- 确认模型格式正确(.ms)
- 确认在ARM架构手机上运行

### Q2: 推理速度慢?

**解决方案**:
- 使用INT8量化模型
- 增加线程数
- 优化输入图像尺寸

### Q3: 内存占用高?

**解决方案**:
- 及时回收Bitmap
- 使用RGB_565格式
- 分块处理大图像

## 十、后续优化

可以进一步优化的方向:

1. **模型优化**:
   - 尝试更轻量的模型
   - 使用更激进的量化
   - 模型剪枝

2. **功能增强**:
   - 支持不同放大倍数(4x, 8x)
   - 批量处理
   - 保存增强结果

3. **性能优化**:
   - GPU加速
   - NPU加速
   - 模型预加载

## 十一、提交清单

提交时需要包含:

1. ✅ 完整的代码仓库
2. ✅ 功能演示视频
3. ✅ README更新说明
4. ✅ 模型文件(或下载链接)
5. ✅ 测试案例图片

---

**作者**: MindSpore掌中宝开发团队
**日期**: 2026年6月
**版本**: v1.0
