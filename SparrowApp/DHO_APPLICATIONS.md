# DHO Applications（DHO Actions 面板）

在 Rigol Sparrow 界面右上角导航栏增加一个 **A** 按钮，点击弹出应用启动面板，
以图标网格形式列出设备上所有带桌面入口的应用（等价于手机桌面的应用列表）。

基于 `master_00.01.05.00.02` 分支。

---

## 界面效果

**入口按钮**：位于导航栏最右侧，滑动栏（函数列表）的右边界停在其左侧。

```
[ RUN/STOP ][ 测量 ][ Default ][ 灵动旋钮 ][ 多窗口 ][ 光标 ][ > ][ A ]
                                                          ↑    ↑
                                                    滑动栏箭头  A 按钮
```

**面板**：640×480，屏幕居中，半透明深色圆角，可拖动（拖标题栏），右上角 X 关闭。

```
┌──────────────────────────────────────┐
│ DHO Applications                  ✕  │
├──────────────────────────────────────┤
│  [图标]  [图标]  [图标]  [图标]  [图标]  [图标] │
│  名称    名称    名称    名称    名称    名称  │
│  [图标]  [图标]                              │
│  名称    名称                                │
└──────────────────────────────────────┘
```

每行 6 个，超出 4 行后自动垂直滚动。

---

## 改动清单

### 1. `res/layout/fragment_navigation_bar.xml`

| 位置 | 改动 |
|---|---|
| 外层匿名容器 | `app:layout_constraintEnd_toStartOf` 由 `@id/app_switch_layout` 改为 `@id/dho_action_entry` |
| `function_list` | `layout_width` 由 `match_parent` 改为 `0.0dip` |
| 新增 | `dho_action_entry`（黑容器）+ `dho_action_inner`（原生按钮）+ `dho_action_label`（绿色 A） |

**关键点**：`function_list` 外面包了一层匿名 `ConstraintLayout`，它才是控制滑动栏宽度的容器。
只改内层 `function_list` 的约束不会生效，必须改外层。

**关键点**：`match_parent` 会让 ConstraintLayout 忽略 `constraintEnd_toStartOf`，
必须用 `0.0dip`（match_constraint）结束约束才会生效。

### 2. `res/layout/popupview_dhoactions.xml`（新建）

原生弹窗结构，复用 Rigol 的控件：

```xml
style="@style/App.PopupWindow.DhoActions"
android:background="@drawable/bg_popup_view"
android:alpha="0.92"
```

- `@id/title` → BasePopupView 自动绑定拖动监听
- `@id/close` → BasePopupView 自动绑定关闭逻辑
- `ScrollView` + `LinearLayout(@id/dho_container)` → 动态填充应用网格

### 3. `res/values/styles.xml`

新增样式：

```xml
<style name="App.PopupWindow.DhoActions" parent="@style/App.PopupWindow">
    <item name="android:layout_width">340.0dip</item>
    <item name="android:layout_height">260.0dip</item>
    <item name="gravity">center</item>
    <item name="isDropdown">false</item>
</style>
```

> 注：实际窗口尺寸由 `DhoActionsPopupView` 构造函数里的 `setWidth(640)` / `setHeight(480)` 决定。
> 样式里的 `layout_width` 读不到，因为 `BasePopupView(int layoutId)` 构造路径的 `AttributeSet` 为 null。

### 4. `smali/com/rigol/scope/NavigationBarFragment.smali`

在 `onCreateView` 的 binding inflate 之后插入按钮初始化：

```smali
invoke-virtual {p1}, FragmentNavigationBarBinding;->getRoot()Landroid/view/View;
move-result-object v0
const v1, 0x7f0a0ba4          # @id/dho_action_entry
invoke-virtual {v0, v1}, Landroid/view/View;->findViewById(I)Landroid/view/View;
move-result-object v0
if-eqz v0, :cond_dho
    new-instance v1, -$$Lambda$NavigationBarFragment$DhoActionsClick;
    invoke-direct {v1, p0}, ...-><init>(Lcom/rigol/scope/NavigationBarFragment;)V
    invoke-virtual {v0, v1}, Landroid/view/View;->setOnClickListener(...)V
:cond_dho
```

同时新增 `dhoActionsOnClick(View)` 方法，通过 `PopupViewManager` 注册并显示弹窗。

**注意**：`.locals` 需要足够数量（原为 1，已改为 3），否则 ART 会抛 `VerifyError`。

**注意**：入口按钮 `dho_action_inner` 的 `clickable` 必须为 `false`，
否则内层消费触摸事件，外层监听器收不到。

### 5. `dhoactions_src/com/rigol/scope/views/DhoActionsPopupView.java`（新建）

面板实现（Java 源码，需编译为 dex）：

```java
public class DhoActionsPopupView extends BasePopupView implements View.OnClickListener {
    public DhoActionsPopupView() {
        super(0x7f0d014f);                    // layout/popupview_dhoactions
        rootView = LayoutInflater.from(context).inflate(0x7f0d014f, null);
        setContentView(rootView);
        setWidth(640);
        setHeight(480);
        this.gravity = Gravity.CENTER;
        loadApps();
    }
}
```

**应用筛选**（与手机桌面一致）：

```java
Intent intent = new Intent(Intent.ACTION_MAIN, null);
intent.addCategory(Intent.CATEGORY_LAUNCHER);
List<ResolveInfo> apps = pm.queryIntentActivities(intent, 0);
```

`CATEGORY_LAUNCHER` 只返回声明了桌面入口的应用，隐藏服务、Provider、后台组件不会出现。

**网格参数**：

| 项 | 值 |
|---|---|
| 每行数量 | 6 |
| 格子尺寸 | 100 × 120 dip |
| 图标尺寸 | 80 × 80 dip |
| 文字字号 | 15sp |
| 文字行数 | 单行，超出显示 `...` |
| 行宽 | 固定 `6 × 100 = 600dip`（保证各行左对齐） |

---

## 构建方法

资源与 smali 部分用 apktool 构建，Java 类需单独编译后作为 `classes3.dex` 注入。

```bash
# 1. 编译 Java
javac -source 8 -target 8 \
      -bootclasspath $ANDROID_JAR \
      -d out com/rigol/scope/views/DhoActionsPopupView.java

# 2. 转 dex
d8 --min-api 25 --output dexout out/com/rigol/scope/views/DhoActionsPopupView.class

# 3. apktool 打包
apktool b SparrowApp -o app.apk

# 4. 注入 classes3.dex
zip app.apk dexout/classes.dex   # 重命名为 classes3.dex 后加入

# 5. 对齐签名
zipalign -p -f 4 app.apk app-aligned.apk
apksigner sign --ks <keystore> --out app-signed.apk app-aligned.apk
```

> 需要 `BasePopupView` 的 stub 才能编译（真实的类在 APK 里，不在 android.jar 中）。

---

## 注意事项

**资源 ID 会随布局变化重新分配。** 每次修改布局后必须重新查询：

```bash
aapt2 dump resources app.apk | grep -E "id/dho_"
```

然后同步更新：
- `NavigationBarFragment.smali` 里的 `0x7f0a0ba4`
- `DhoActionsPopupView.java` 里的 `0x7f0a0ba7`（容器）和 `0x7f0d014f`（布局）

---

## 已知限制

- 面板内容为静态快照，安装/卸载应用后需重新打开面板才会刷新
- 图标加载在 UI 线程，应用较多时首次打开可能有短暂卡顿
- 未实现长按菜单（应用信息、卸载等）
