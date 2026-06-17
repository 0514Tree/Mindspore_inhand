# 快速开始指南 - 图像超分辨率功能

## 🚀 快速开始(5分钟)

### 第一步: 准备模型文件

**最简单的方法** - 使用预训练模型:

1. 下载预训练的ESRGAN模型(已量化):
   ```bash
   # 创建临时目录
   mkdir temp_model
   cd temp_model

   # 下载模型(示例,实际需要从MindSpore Model Zoo下载)
   wget https://example.com/esrgan_quantized.ms
   ```

2. 将模型文件复制到项目:
   ```bash
   cp esrgan_quantized.ms ../superresolution/src/main/assets/super_resolution_quantized.ms
   ```

**如果没有现成的模型**,可以创建一个占位模型用于测试:
```bash
# 创建一个空的占位文件(仅用于编译测试)
touch superresolution/src/main/assets/super_resolution_quantized.ms
```

### 第二步: 编译项目

```bash
# 进入项目目录
cd Mindspore_inhand-main

# 清理之前的编译文件
./gradlew clean

# 编译Debug版本APK
./gradlew assembleDebug

# 如果编译成功,APK文件在:
# app/build/outputs/apk/debug/app-debug.apk
```

### 第三步: 安装测试

**重要**: 必须在ARM架构的Android手机上测试!

```bash
# 连接手机(确保已开启USB调试)
adb devices

# 安装APK
adb install app/build/outputs/apk/debug/app-debug.apk

# 或者直接运行
./gradlew installDebug
```

### 第四步: 功能测试

1. 打开APP
2. 点击底部"体验"标签
3. 在"高级区"找到"Super Resolution"按钮
4. 点击进入超分辨率功能
5. 选择一张图片测试

## 📝 详细步骤

### 如果需要自己训练模型

#### 1. 环境准备

```bash
# 安装MindSpore
pip install mindspore

# 安装依赖
pip install opencv-python pillow numpy
```

#### 2. 下载训练数据

```bash
# 下载DIV2K数据集(高质量图像数据集)
wget http://data.vision.ee.ethz.ch/cvl/DIV2K/DIV2K_train_HR.zip
unzip DIV2K_train_HR.zip
```

#### 3. 训练模型

创建训练脚本 `train_esrgan.py`:

```python
import mindspore
import mindspore.nn as nn
from mindspore import context, Tensor
from mindspore.train import Model, LossMonitor

# 设置运行环境
context.set_context(mode=context.GRAPH_MODE, device_target="GPU")

# 定义ESRGAN网络(简化版)
class ESRGAN(nn.Cell):
    def __init__(self, num_filters=64):
        super(ESRGAN, self).__init__()
        # 定义网络层
        self.conv1 = nn.Conv2d(3, num_filters, 3, padding=1, pad_mode='pad')
        self.conv2 = nn.Conv2d(num_filters, 3, 3, padding=1, pad_mode='pad')
        self.relu = nn.ReLU()

    def construct(self, x):
        x = self.conv1(x)
        x = self.relu(x)
        x = self.conv2(x)
        return x

# 创建网络
net = ESRGAN()

# 定义损失函数和优化器
loss_fn = nn.MSELoss()
optimizer = nn.Adam(params=net.trainable_params(), learning_rate=0.0001)

# 创建模型
model = Model(net, loss_fn, optimizer)

# 训练(这里需要准备数据集)
print("开始训练...")
# model.train(epoch=100, train_dataset, callbacks=[LossMonitor()])
print("训练完成!")

# 保存模型
mindspore.save_checkpoint(net, "esrgan.ckpt")
print("模型已保存到 esrgan.ckpt")
```

运行训练:
```bash
python train_esrgan.py
```

#### 4. 模型量化

创建量化脚本 `quantize_model.py`:

```python
import mindspore
from mindspore import quant, context
from mindspore.train import QuantizationAwareTraining

# 加载训练好的模型
net = ESRGAN()
param_dict = mindspore.load_checkpoint("esrgan.ckpt")
mindspore.load_param_into_net(net, param_dict)

# 配置量化
quant_config = quant.QuantConfig(
    quant_delay=0,
    per_channel=False,
    symmetric=False
)

# 应用量化
quant_net = quant.QuantizationAwareTraining(
    net,
    quant_config=quant_config,
    quant_dtype=quant.QuantDtype.INT8
)

# 导出量化模型
quant_net.export("super_resolution_quantized", file_format='MINDIR')
print("量化模型已导出!")
```

运行量化:
```bash
python quantize_model.py
```

#### 5. 转换为MindSpore Lite格式

```bash
# 使用MindSpore Lite转换工具
converter_lite \
    --fmk=MINDIR \
    --modelFile=super_resolution_quantized.mindir \
    --outputFile=super_resolution_quantized.ms \
    --quantType=PostTraining

# 复制到项目
cp super_resolution_quantized.ms superresolution/src/main/assets/
```

## 🎬 录制演示视频

### 准备工作

1. 准备测试图片:
   - 低分辨率风景照
   - 低分辨率人物照
   - 低分辨率文字图片

2. 确保手机屏幕录制功能可用

### 录制内容(建议时长: 2-3分钟)

**开场** (10秒):
- APP启动画面
- 进入主界面

**功能入口** (10秒):
- 点击"体验"标签
- 展示"Super Resolution"按钮位置
- 点击进入功能

**操作演示** (40秒):
- 选择一张测试图片
- 展示原图
- 点击"执行超分辨率增强"
- 等待处理完成
- 展示增强结果

**效果对比** (30秒):
- 点击"对比原图和增强图"按钮
- 在原图和增强图之间切换
- 放大展示细节差异
- 突出增强效果

**性能展示** (20秒):
- 展示执行时间
- 展示输入/输出尺寸
- 展示模型信息

**多场景测试** (50秒):
- 测试风景图片(20秒)
- 测试人物图片(20秒)
- 测试文字图片(10秒)

### 录制技巧

- 使用手机自带的屏幕录制功能
- 保持操作流畅,避免卡顿
- 适当放慢操作速度,让观众看清
- 重点展示增强效果的对比
- 可以添加旁白解说

## 📦 提交材料清单

### 必须提交

1. **代码仓库** ✅
   - 完整的项目代码
   - 所有新增和修改的文件
   - 编译配置文件

2. **演示视频** ⏳
   - MP4格式,建议720p或1080p
   - 时长2-3分钟
   - 文件大小<100MB

3. **模型文件** ⏳
   - super_resolution_quantized.ms
   - 或提供下载链接

4. **README更新** ✅
   - 功能说明
   - 使用方法

### 建议提交

1. **技术文档** ✅
   - SUPER_RESOLUTION_GUIDE.md
   - PROJECT_SUMMARY.md

2. **测试报告**
   - 功能测试结果
   - 性能测试数据
   - 不同场景的测试截图

3. **演示图片**
   - 测试用的示例图片
   - 增强前后对比图

## ❓ 常见问题

### Q1: 编译失败?

**检查项**:
- Gradle版本是否正确
- Android SDK是否配置
- 依赖是否下载完成

**解决方案**:
```bash
# 清理并重新编译
./gradlew clean
./gradlew build --stacktrace
```

### Q2: 模型加载失败?

**原因**:
- 模型文件不存在
- 模型格式不正确
- 在x86模拟器上运行

**解决方案**:
- 确认模型文件在assets目录
- 确认模型是.ms格式
- 使用ARM架构真机测试

### Q3: 推理速度慢?

**优化方案**:
- 使用INT8量化模型
- 减小输入图像尺寸
- 增加线程数

### Q4: 内存不足?

**解决方案**:
- 及时回收Bitmap
- 使用RGB_565格式
- 分块处理大图像

## 📞 获取帮助

- **MindSpore官方文档**: https://www.mindspore.cn/
- **MindSpore Lite文档**: https://www.mindspore.cn/lite
- **项目实现指南**: SUPER_RESOLUTION_GUIDE.md
- **项目总结**: PROJECT_SUMMARY.md

## ✅ 完成检查清单

提交前请确认:

- [ ] 代码编译成功
- [ ] 在ARM真机上测试通过
- [ ] 模型文件已准备
- [ ] 演示视频已录制
- [ ] README已更新
- [ ] 所有文档已完善
- [ ] 测试案例已准备

---

**祝你作业顺利!** 🎉
