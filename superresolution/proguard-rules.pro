# Add project specific ProGuard rules here.
# You can control the set of applied configuration rules using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS interfaces, you need
# to uncomment the following lines and specify the fully qualified class name
# to the JavaScript interface class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# failing stack traces you can inspect.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Keep MindSpore Lite classes
-keep class com.mindspore.lite.** { *; }
-keep class com.mindspore.superresolution.** { *; }

# Keep ARouter generated classes
-keep public class com.alibaba.android.arouter.routes.**{*;}
-keep class * implements com.alibaba.android.arouter.facade.template.IRouteGroup{*;}
-keep class * implements com.alibaba.android.arouter.facade.template.IProviderGroup{*;}
-keep class * implements com.alibaba.android.arouter.facade.template.IRouteRoot{*;}

# Keep all public methods in Activity classes
-keepclassmembers class * extends android.app.Activity {
   public <methods>;
}
