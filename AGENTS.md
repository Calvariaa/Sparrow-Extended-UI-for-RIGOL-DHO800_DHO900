# AGENTS.md

> # ⛔ 绝对禁止：不得改动设备系统分区
>
> **禁止对示波器的 `/system`、`/vendor`、`/boot` 等系统分区做任何写操作。**
>
> 具体禁止（不限于）：
> - `mount -o rw,remount /system`
> - 重命名 / 移动 / 删除 / 替换 `/system` 下任何文件
>   （例如曾经错误地执行 `mv /system/app/Sparrow/Sparrow.apk xxx.disabled`）
> - 修改 `/system/app`、`/system/framework`、`/system/lib64` 等内容
> - 任何 `rm` / `mv` / `cp` / `chmod` 作用于系统分区
>
> **设备对 Agent 是只读的。** 允许的操作仅限于：
> - 读取（`ls`、`cat`、`md5sum`、`pull`、`dumpsys`、`logcat` 等）
> - 安装/卸载 `/data/app` 下的普通应用（`adb install` / `adb uninstall`）
> - 修改 `/sdcard` 下的用户数据
> - 点击/滑动等 UI 操作
>
> **遇到安装或签名冲突时，停下来向用户报告现象，由用户决定。**
> 不要自作主张去改系统分区"解决"问题。
>
> 恢复现场也不能当作理由——从一开始就不该写。/system 是只读的，
> 写操作本身可能因意外中断导致设备无法启动。

---

本仓库是 Rigol DHO800/900 系列示波器的 Sparrow 界面改装工程（apktool 反编译工程）。

本文件记录**已验证的**工程约定、可复现操作步骤，以及踩过的坑。
新改动前请先读本文件，尤其是「踩坑」章节。

---

## 1. 工程结构

```
SparrowApp/                  apktool 反编译工程（不是 Gradle 项目）
├── AndroidManifest.xml      当前生效的清单（见下方变体说明）
├── AndroidManifest-System.xml    sharedUserId="android.uid.system"
├── AndroidManifest-MRiscoC.xml   sharedUserId="org.mriscoc.shared"
├── apktool.yml              apktool 配置（版本号、sdk、doNotCompress 等）
├── res/                     资源
├── smali/                   dex 1
├── smali_classes2/          dex 2
├── lib/                     native 库
├── original/                原始清单备份
└── dhoactions_src/          本项目新增的 Java 源码（需单独编译为 dex，见 §4）
```

**重要**：这是 apktool 工程，**没有 `build.gradle` / `settings.gradle`**，
Android Studio 无法作为 Android 项目打开（Design Editor 需要 gradle sync）。
查看/编辑 XML 请用文本编辑器，或用 AS 的纯文本模式。

---

## 2. 工具链

| 工具 | 版本 | 说明 |
|---|---|---|
| apktool | **2.12.1** | 与 `apktool.yml` 的 `version: 2.12.1` 匹配，不要用 2.9.x |
| JDK | 21 | apktool 2.12.1 需要 |
| build-tools | 34.0.0 | 提供 `aapt2` / `zipalign` / `apksigner` / `d8` |
| android.jar | android-31 | javac 的 bootclasspath |

apktool 2.12.1 使用 **aapt2** 构建资源，比 2.9.x 的 aapt1 严格得多（见 §7 坑 1）。

---

## 3. 构建与安装（基础流程）

```bash
# 打包
apktool b SparrowApp -o out.apk

# 对齐 + 签名
zipalign -p -f 4 out.apk out-aligned.apk
apksigner sign --ks <keystore> --ks-pass pass:<pass> \
    --ks-key-alias <alias> --key-pass pass:<pass> \
    --v2-signing-enabled true --out out-signed.apk out-aligned.apk

# 安装（必须带 --user 0，见 §7 坑 5）
adb install -r -g --user 0 out-signed.apk
```

> ## 安装铁律：设备已装改装版后，只覆盖不卸载
>
> **一旦 `/data/app` 里装的是本项目签名（`dab017bf…`）的版本，
> 此后每次更新一律直接覆盖安装：**
>
> ```bash
> adb install -r -g --user 0 new.apk
> ```
>
> 不要再执行 `pm uninstall` / `adb uninstall` / `pm clear`。
> 那几个步骤只在**首次安装**（设备还是原厂签名）时才需要，见 §3.1。
>
> 为什么不能卸：`pm uninstall` 删掉 `/data/app` 的改装版后，系统回退到
> `/system/app/Sparrow/Sparrow.apk`（原厂签名），此时我们的签名版本
> 报 `INSTALL_FAILED_SHARED_USER_INCOMPATIBLE` 装不进去，而预装版又
> 卸不掉（`DELETE_FAILED_INTERNAL_ERROR`），只能回头重做 §3.1 的全套流程。
>
> 判断当前是哪种情况：
> ```bash
> adb shell pm path com.rigol.scope
> # /data/app/...  → 已是改装版，直接覆盖
> # /system/app/... → 还是预装版，需要走 §3.1
> ```

### 3.1 首次安装 / 从原厂签名切换（官方流程）

设备上只有原厂签名的 `/system/app/Sparrow/Sparrow.apk` 时，
必须先把预装包禁用，否则 `sharedUserId=android.uid.system` 冲突。

```bat
adb connect ###.###.###.###:55555
adb root

:: 停进程 + 清数据 + 卸载
adb shell am force-stop com.rigol.launcher
adb shell am force-stop com.rigol.scope
adb shell pm clear com.rigol.scope
adb shell pm uninstall com.rigol.scope
adb shell pm uninstall --user 0 com.rigol.scope

:: 安装
adb install -g -r "Sparrow.apk"
adb reboot
```

**若上一步报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE` 或
`INSTALL_FAILED_SHARED_USER_INCOMPATIBLE`**，再执行：

```bat
adb shell
su
mount -o rw,remount /system
mv /system/app/Sparrow/Sparrow.apk /system/app/Sparrow/Sparrow.apk.disabled
rm -rf /data/app/com.rigol.scope-1
sync
reboot
```

重启后再 `adb install -g -r "Sparrow.apk"` 即可成功。

**执行注意**
- 这是本项目官方文档给出的唯一允许写 `/system` 的场景，
  且只做「重命名」，不删除、不替换文件内容
- 操作前先记录原始 md5，便于事后核验：
  ```bash
  adb shell md5sum /system/app/Sparrow/Sparrow.apk
  # 应为 5b3532cf29602931a4626094264ecfbe
  ```
- 完成后把 `/system` 改回只读：`mount -o ro,remount /system`
- `pm uninstall com.rigol.scope`（不带 `--user 0`）必然报
  `DELETE_FAILED_INTERNAL_ERROR`，这是预期行为，继续执行下一条即可
- 想彻底恢复原厂状态：把 `.disabled` 改回 `.apk` 后重启

签名方案说明：`minSdkVersion=25`，Android 7.0+ 只认 v2+，
`apksigner` 会自动跳过 v1，`--v1-signing-enabled true` 无效，属正常现象。

---

## 4. 含 Java 代码的构建流程（两个 dex 以上）

`dhoactions_src/` 下的 Java 源码**不能**直接 put 进工程让 apktool 处理
（apktool 只处理 smali）。正确流程：

### 4.1 准备 BasePopupView stub

`javac` 需要 `BasePopupView` 才能编译，但它不在 `android.jar` 里。
写一个只含签名的最小 stub：

```java
package com.rigol.scope.views.baseview;

import android.content.Context;
import android.view.View;
import android.widget.PopupWindow;

public class BasePopupView extends PopupWindow {
    protected Context context;   // 真实类里是 protected 字段
    protected int gravity;       // 真实类里是 protected 字段

    public BasePopupView(int layoutId) { super(); }
    public void setContentView(View v) { }
    protected void onShow() { }
    public void dismiss() { }
}
```

**stub 只用于编译，绝不能打进 dex**，否则运行时会覆盖真实类。

### 4.2 编译并转 dex

```bash
javac -source 8 -target 8 -bootclasspath <android.jar> -d out \
      BasePopupView.java DhoActionsPopupView.java

d8 --min-api 25 --output dexout out/com/rigol/scope/views/DhoActionsPopupView.class
```

只传**实际要打包的 class**给 d8，不传 stub。

### 4.3 注入 APK

```bash
apktool b SparrowApp -o app.apk          # 先正常打包
cp app.apk app-inject.apk
cd <dexout 目录> && cp classes.dex classes3.dex
zip app-inject.apk classes3.dex          # 作为 classes3.dex 加入
zipalign -p -f 4 app-inject.apk app-aligned.apk
apksigner sign ... app-aligned.apk
```

Android 原生支持多 dex，`classes3.dex` 会被自动加载，无需改 `apktool.yml`。

验证：

```bash
dexdump -f classes3.dex | grep -E "class_defs_size|Class descriptor"
# 应只有 1 个类，且不是 BasePopupView
```

---

## 5. 使用 Rigol 原生弹窗（BasePopupView）

### 5.1 必须提供的 ID

`BasePopupView` 在 `setContentView()` 里自动完成两件事，
**前提是布局里存在对应 ID**：

| ID | 作用 | 缺失后果 |
|---|---|---|
| `@id/title` (0x7f0a0909) | 绑定 `DragViewUtil$PopupWindowTouchListener` | 窗口**不可拖动** |
| `@id/close` (0x7f0a01f8) | 绑定关闭逻辑 | 右上角**没有 X** |

参考 `res/layout/base_popupview_title.xml`，那是官方的标题栏模板。

```xml
<TextView android:id="@id/title" android:text="..."
    style="@style/App.Title.PopupWindow"
    app:layout_constraintStart_toStartOf="parent"
    app:layout_constraintTop_toTopOf="parent" />

<ImageView android:id="@id/close"
    android:layout_width="27.0dip" android:layout_height="27.0dip"
    android:src="@drawable/ic_close"
    app:layout_constraintBottom_toBottomOf="@id/title"
    app:layout_constraintEnd_toEndOf="parent"
    app:layout_constraintTop_toTopOf="@id/title" />
```

### 5.2 半透明背景

原生弹窗背景是 `@drawable/bg_popup_view`（`#ff1e292b` + 8dip 圆角 + 1dip 描边），
配合 `android:alpha` 实现半透明：

```xml
<androidx.constraintlayout.widget.ConstraintLayout
    android:background="@drawable/bg_popup_view"
    android:alpha="0.92"
    style="@style/App.PopupWindow.DhoActions" ... >
```

### 5.3 窗口尺寸必须显式设置

**`BasePopupView(int layoutId)` 构造路径的 `AttributeSet` 为 null**，
`obtainStyledAttributes(null, ..., defStyleAttr=0, 0)` 读不到样式里的
`layout_width` / `layout_height` / `gravity`，全部走默认值：

```smali
const/4 p2, -0x1                     # 默认 width = MATCH_PARENT
invoke-virtual {p1, p3, p2}, TypedArray;->getLayoutDimension(II)I
invoke-virtual {p0, p2}, BasePopupView;->setWidth(I)V
```

结果就是**窗口铺满全屏且不居中**。必须在构造函数里显式设置：

```java
setWidth(640);
setHeight(480);
this.gravity = Gravity.CENTER;   // 0x11，showR() 里专门判断此值走居中分支
```

样式里的 `layout_width` 仅供阅读，运行时无效——不要以为改了样式就能改尺寸。

### 5.4 显示弹窗

```java
PopupViewManager mgr = PopupViewManager.getInstance();
mgr.add(DhoActionsPopupView.class, popup);
mgr.show(DhoActionsPopupView.class);       // 返回 void，不是 BasePopupView
```

---

## 6. 在导航栏添加按钮

导航栏由 `NavigationBarFragment` 管理，布局是
`res/layout/fragment_navigation_bar.xml`（**不是** `activity_main.xml`）。

### 6.1 结构（关键）

```
ConstraintLayout (根)
├── navigation_bar_layout         左侧功能区（wrap_content）
├── 匿名 ConstraintLayout          ← 真正的滑动栏容器，控制整体宽度
│   ├── function_list             RecyclerView，宽度必须 0.0dip
│   ├── function_list_left_arrow
│   └── function_list_right_arrow
├── dho_action_entry              ← 新增按钮（需约束在这个位置）
└── app_switch_layout             visibility="gone"
```

### 6.2 让滑动栏在 A 按钮左侧停住

**必须同时改两处**：

```xml
<!-- ① 匿名容器：结束约束改到 A 按钮 -->
<androidx.constraintlayout.widget.ConstraintLayout
    android:layout_width="0.0dip"
    app:layout_constraintEnd_toStartOf="@id/dho_action_entry"
    app:layout_constraintStart_toEndOf="@id/navigation_bar_layout" ...>

    <!-- ② function_list：必须 0.0dip -->
    <RecyclerView android:id="@id/function_list"
        android:layout_width="0.0dip"
        app:layout_constraintEnd_toStartOf="@id/dho_action_entry"
        app:layout_constraintStart_toEndOf="@id/navigation_bar_layout" ... />
</...>
```

只改 ② 不生效，因为 ① 才是宽度控制者。

### 6.3 按钮样式：两层结构

要做出「黑色容器 + 内部原生按钮 + 文字」的层次，必须嵌套两层：

```xml
<!-- 外层：黑色圆角容器，与导航栏其它区块同色 -->
<ConstraintLayout android:id="@+id/dho_action_entry"
    android:layout_width="44.0dip" android:layout_height="match_parent"
    android:background="?custom_attr_item_bg"
    app:layout_constraintEnd_toEndOf="parent"
    app:layout_constraintTop_toTopOf="parent"
    app:layout_constraintBottom_toBottomOf="parent">

    <!-- 内层：原生按钮外观（带边框的深灰块） -->
    <ConstraintLayout android:id="@+id/dho_action_inner"
        android:layout_width="34.0dip" android:layout_height="42.0dip"
        android:background="@drawable/sel_rectangle_gray"
        android:focusable="false"
        android:clickable="false" ...>     <!-- 见 §7 坑 4 -->

        <TextView android:id="@+id/dho_action_label"
            android:text="A" android:textColor="#ff8fdf5f"
            android:textSize="22.0sp" android:gravity="center"
            android:layout_width="0.0dip" android:layout_height="0.0dip" ... />
    </ConstraintLayout>
</ConstraintLayout>
```

背景资源对照：

| 资源 | 外观 | 用途 |
|---|---|---|
| `?custom_attr_item_bg` | `darker_gray` + 8dip 圆角，无描边 | 导航栏区块容器的标准背景 |
| `@drawable/sel_rectangle_gray` | `blue_grayish` + `#ff7a878e` 描边 + 5dip 圆角 | 按钮（含按下态） |
| `@drawable/bg_popup_view` | `#ff1e292b` + 8dip 圆角 + 描边 | 弹窗背景 |

### 6.4 绑定点击

**在 `NavigationBarFragment.onCreateView` 里绑定，不要在 `MainActivity` 里绑**（见 §7 坑 3）：

```smali
# 位于 binding inflate + iput-object 之后
invoke-virtual {p1}, FragmentNavigationBarBinding;->getRoot()Landroid/view/View;
move-result-object v0
const v1, 0x7f0a0ba4                        # @id/dho_action_entry
invoke-virtual {v0, v1}, Landroid/view/View;->findViewById(I)Landroid/view/View;
move-result-object v0
if-eqz v0, :cond_dho
    new-instance v1, -$$Lambda$NavigationBarFragment$DhoActionsClick;
    invoke-direct {v1, p0}, ...-><init>(Lcom/rigol/scope/NavigationBarFragment;)V
    invoke-virtual {v0, v1}, Landroid/view/View;->setOnClickListener(...)V
:cond_dho
```

`findViewById` 必须从 `binding.getRoot()` 开始，**不能用 Activity 的**。

---

## 7. 踩坑清单

按发生顺序，都是实际调试出来的。

### 坑 1：aapt1 → aapt2 的资源冲突

**现象**
```
error: resource 'drawable/xxx' has a conflicting value for configuration ()
```

**原因** 同名资源存在两种格式（如 `bg_item_vertical.xml` 与 `bg_item_vertical.png`）。
apktool 2.9.x 用 aapt1 会放过，2.12.1 的 aapt2 直接报错。

**解决** 删除或重命名多余的一个（参考仓库惯例：改成 `.old` 后缀，
且必须放在不会被 aapt 扫描的目录，否则会被当未知文件打进 APK）。

### 坑 2：`<adaptive-icon>` 要求 API 26+

**现象**
```
error: <adaptive-icon> elements require a sdk version of at least 26
```

**原因** `minSdkVersion` 降到 25 时，`mipmap-anydpi/` 下的 adaptive-icon 无法编译。

**解决** 把 adaptive-icon 改成普通 bitmap 引用：

```xml
<bitmap xmlns:android="http://schemas.android.com/apk/res/android"
    android:src="@mipmap/ic_launcher" />
```

### 坑 3：`MainActivity.findViewById` 找不到 Fragment 里的控件

**现象** 按钮渲染正常，但点击完全无反应，日志空白。

**原因** A 按钮在 `NavigationBarFragment` 的布局里。`MainActivity.onCreate` 中
`setContentView` 后立刻调 `findViewById` 时，Fragment 还没 inflate，返回 null，
代码静默 `return-void`。

**解决** 在 `NavigationBarFragment.onCreateView` 里从 `binding.getRoot()` 查找并绑定。

### 坑 4：内层 `clickable=true` 吞掉点击事件

**现象** 同上，点击无反应，但调试日志证明 `findViewById` 找到了按钮、
`setOnClickListener` 也执行了。

**原因** 外层绑了监听器，但触摸先到内层 `dho_action_inner`；
它 `clickable="true"` 会消费事件，不再分发给外层。

**解决** 内层 `android:clickable="false"`、`android:focusable="false"`，让事件穿透。

### 坑 5：`adb install` 报 Success 但应用没装上

**现象**
```
adb install -g -r app.apk
Success
adb shell pm list packages | grep rigol   # 找不到
adb shell pm path com.rigol.scope         # 有
adb shell am start ...                    # Error type 3: Activity does not exist
```

**原因** 用户维度未正确注册。

**解决** 统一使用 `--user 0`：

```bash
adb install -r -g --user 0 app.apk
```

### 坑 6：smali 寄存器不足 → `VerifyError`

**现象** 应用**启动即崩溃**（不是点击后崩）：
```
java.lang.VerifyError: Verifier rejected class ...
  register v1 has type Uninitialized Reference ...
  but expected Reference: ...NavigationBarFragment
```

**原因** 插入代码时用了 v0、v1，但方法原本是 `.locals 1`（只有 v0 可用），
v1 溢出到参数寄存器，覆盖了 `p1`。

**解决** 改 `.locals`：

```smali
.method public onCreateView(...)Landroid/view/View;
    .locals 3      # 原为 1
```

**要点**：`VerifyError` 是**类加载期**错误，表现为「应用一启动就崩」，
与具体业务逻辑无关。改 smali 后先确认寄存器数量。

### 坑 7：`NoSuchMethodError` —— stub 里多加的方法

**现象** 点击后崩溃：
```
java.lang.NoSuchMethodError: No virtual method getContext()Landroid/content/Context;
  in class Lcom/rigol/scope/views/DhoActionsPopupView;
```

**原因** 为了让 Java 编译通过，在 stub 里加了 `getContext()`，
但真实 `BasePopupView` 没有这个方法（只有 `protected Context context` 字段）。
stub 仅编译期存在，运行时链接失败。

**解决** 只用真实类确实拥有的成员：

```java
Context ctx = context;                       // 而不是 getContext()
context.getPackageManager()                  // 而不是 getContext().getPackageManager()
```

**原则：stub 只能声明已在真实类中确认存在的成员**，用 `grep` 在反编译 smali 中核实。

### 坑 8：`match_parent` 让 ConstraintLayout 忽略结束约束

**现象** 无论如何修改 `constraintEnd_toStartOf`，控件宽度都不变。

**原因** ConstraintLayout 里 `layout_width="match_parent"` 会试图匹配父容器，
**忽略** `constraintEnd_*`。

**解决** 改为 `0.0dip`（match_constraint），结束约束才生效。

### 坑 9：改布局后资源 ID 重新分配

**现象** 改完布局，之前能用的功能突然失效（点击无反应、或点击崩溃）。

**原因** `@+id/xxx` 的 ID 由 aapt 按字母序**重新分配**，
布局变动会改变已有 ID 的数值。代码里的硬编码 ID（smali 和 Java 都有）随即失效。

**解决** 每次改布局后重新查询并同步更新：

```bash
aapt2 dump resources app.apk | grep -E "id/dho_|layout/popupview_dhoactions"
```

本项目涉及的硬编码 ID：

| 用途 | 位置 |
|---|---|
| `@id/dho_action_entry` | `NavigationBarFragment.smali` |
| `@id/dho_container` | `DhoActionsPopupView.java` |
| `layout/popupview_dhoactions` | `DhoActionsPopupView.java`（super + inflate） |

**建议**：新增控件优先复用 `@id/` 里已存在的稳定 ID，
或把 ID 集中写到一个常量类中统一引用，避免散落硬编码。

### 坑 10：GitHub Release 附件上传域名

**现象**
```
POST https://api.github.com/repos/{owner}/{repo}/releases/{id}/assets?name=x.apk
→ 404 Not Found
```

**原因** Release 附件必须走**独立域名** `uploads.github.com`。

**解决**
```
POST https://uploads.github.com/repos/{owner}/{repo}/releases/{id}/assets?name=x.apk
```

### 坑 11：安装报 SHARED_USER_INCOMPATIBLE 时误改系统分区

**现象**
```
adb install xxx.apk
Failure [INSTALL_FAILED_SHARED_USER_INCOMPATIBLE:
  Package com.rigol.scope tried to change user android.uid.system]
adb shell pm path com.rigol.scope
package:/system/app/Sparrow/Sparrow.apk      ← 回退到了预装版
adb shell pm uninstall com.rigol.scope
Failure [DELETE_FAILED_INTERNAL_ERROR]        ← 预装版卸不掉
```

**原因** `pm uninstall` 删掉的是 `/data/app` 里的改装版。删完后
`pm path` 自动回退到 `/system/app/Sparrow/Sparrow.apk`（原厂签名），
于是我们的签名版本无法覆盖安装。

**错误做法（已禁止）** 当时在**没有用户授权、也没有走官方流程**的情况下，
自行执行了 `mv /system/app/Sparrow/Sparrow.apk Sparrow.apk.disabled`，
并顺手 `mount -o rw,remount /system`。

问题不在于「重命名预装包」这个动作本身——官方首装流程确实需要它（见 §3.1）。
问题在于：**擅自对只读系统分区动手，且没有备份记录、没有事先报告。**

**正确做法**
1. 先判断是哪种情况：
   ```bash
   adb shell pm path com.rigol.scope
   ```
   - `/data/app/...` → 已是改装版，直接 `adb install -r -g --user 0`，**不要卸载**
   - `/system/app/...` → 回退到预装版，需要走 §3.1 完整流程
2. 若需要禁用预装包，**先向用户报告并取得同意**
3. 操作前记录 `md5sum /system/app/Sparrow/Sparrow.apk` 作为回滚依据
4. 严格照 §3.1 的命令执行，完成后 `mount -o ro,remount /system`
5. 任何时候都不删除、不替换系统分区内的文件内容

**验证设备未被污染**
```bash
adb shell md5sum /system/app/Sparrow/Sparrow.apk
# 应与首次备份一致，本机为 5b3532cf29602931a4626094264ecfbe
adb shell mount | grep ' /system '
# 应为 ro
```

---

## 8. 应用列表筛选（与手机桌面一致）

要列出「手机上桌面会显示的应用」，用 `CATEGORY_LAUNCHER` 查询：

```java
Intent intent = new Intent(Intent.ACTION_MAIN, null);
intent.addCategory(Intent.CATEGORY_LAUNCHER);
List<ResolveInfo> apps = pm.queryIntentActivities(intent, 0);
```

`CATEGORY_LAUNCHER` 的语义就是「应在启动器显示」，因此：

- ✅ 有桌面入口的应用
- ❌ 系统服务、Provider、无 launcher 入口的隐藏应用

**不要用** `getInstalledApplications()`——它返回全部已安装包，
包括本不该出现在桌面上的组件。

图标与名称：

```java
Drawable icon = ri.loadIcon(pm);      // 不是 pm.loadIcon(ri.activityInfo)
CharSequence label = ri.loadLabel(pm);
```

`PackageManager` 没有 `loadIcon(ActivityInfo)` 重载；
用 `ResolveInfo.loadIcon(PackageManager)`。

---

## 9. 蜂鸣器开关（供参考）

底部栏那个喇叭图标控制的是**蜂鸣器**，不是音频输出。

```
SettingsBarFragment.lambda$onCreateView$6
  → UtilityParam.saveBeeper(!current)
  → setBeeper(value)                            # 仅更新 UI 状态
  → saveBool(MSG_APP_UTILITY_BEEPER, value)     # 0x5902，下发固件
```

`MessageID.MSG_APP_UTILITY_BEEPER = 0x5902`。

设备树佐证（RK3399）：`es8323-sound` 是真实音频 codec，但没有接扬声器；
蜂鸣器由固件通过 PWM/GPIO 驱动，只有开/关两态，无音量调节。

---

## 10. 设备环境参考

```
ROM        : rk3399_rigol-userdebug 7.1.2 NHG47K eng.adil.20240829.160056 dev-keys
Android    : 7.1.2 (API 25)
SoC        : RK3399
RAM        : 2GB
屏幕       : 1024x600, 228dpi
adb        : 网络 adb, 端口 55555, ro.adb.secure=0（免授权弹窗）
system 分区: 只读，remount 需 root
```

系统 preinstall 有两份 Sparrow：
```
/system/app/Sparrow/Sparrow.apk      00.01.03.00.06（原厂）
/data/app/com.rigol.scope-1/base.apk 当前安装版本
```

`/system/app/Sparrow/` 里的 launcher（`com.rigol.launcher`）带有
`Watchdog` 服务（独立进程 `:Watchdog`，priority=1000），负责：
OTA 升级、拉起 `com.rigol.scope`、崩溃日志收集、待机/恢复模式控制。

**注意**：`com.rigol.launcher` 的 `MainActivity` 承载电源管理
（`standbyReceiver` 只在 Activity 运行时注册）。把它设为非默认桌面会导致
**休眠后无法唤醒**，只能长按电源键强制重启。换桌面需谨慎。

---

## 11. 其它约定

- **不要创建 `CLAUDE.md`** 作为本文件的替代，本文件就是本仓库的知识库
- 修改 smali 后先确认 `.locals` 数量足够
- 新增 Java 类一律放 `dhoactions_src/`，按 §4 流程编译注入
- 提交前用 `aapt2 dump resources` 复核所有硬编码 ID
- 签名更换后必须 `adb uninstall` 再装（签名不匹配无法覆盖安装）
