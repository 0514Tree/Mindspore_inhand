# MindSpore inhand 掌中宝

## 软件描述
软件集成了一些用mindspore训练的模型，包括图像分类、目标检测、语义分割、**图像超分辨率**等，用于展示mindspore的功能和性能。

## 软件功能一览

<p align = "center"> 
<img src="image.png" width="50%" height="50%" >
</p>

## 🆕 新增功能

### 图像超分辨率增强 (Super Resolution)
- **功能**: 使用AI模型将低分辨率图像增强为高分辨率图像
- **模型**: ESRGAN (Enhanced Super-Resolution GAN)
- **量化**: INT8量化,模型大小<10MB
- **效果**: 2倍图像放大,细节恢复清晰
- **入口**: 体验 → 高级区 → Super Resolution

**使用流程**:
1. 选择图片(相册或拍照)
2. 点击"执行超分辨率增强"
3. 查看增强结果和性能信息
4. 对比原图和增强图

**技术特点**:
- ✅ INT8量化模型,推理速度快
- ✅ 多线程优化,性能优异
- ✅ 原图/增强图对比展示
- ✅ 完整的性能统计信息

## 软件问题汇总
1. 问题1：软件只能在arm架构的手机上加载网络模型，在x86虚拟安卓机上无法加载。
   ![alt text](image-1.png)
2. 舞蹈梦工程无法使用，页面显示不齐全。
   ![alt text](image-2.png)
   该页面被设置为了横屏，但是页面是按竖屏设计的所以显示不全，只有半屏。更改后正常显示。
3. Quick Start内容网页都已经失效，打开后为空页面。
   <p align = "center">
   <img src="image-3.png" width="50%" height="50%" >
   </p>




