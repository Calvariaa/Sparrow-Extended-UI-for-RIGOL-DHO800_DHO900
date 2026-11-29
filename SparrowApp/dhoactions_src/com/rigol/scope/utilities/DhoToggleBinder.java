package com.rigol.scope.utilities;

import android.content.Context;
import android.view.View;
import android.widget.CompoundButton;

import com.rigol.scope.views.SwitchButton;

/**
 * 基本设置页两个新增开关的绑定与响应。
 *
 * 由 UtilitySetupSettingAdapter 的 ViewHolder 在构造时调用 {@link #bind(View)}，
 * 由 UtilitySetupSettingAdapter.updateSwitchButton() 调用 {@link #refresh(Context, View)}。
 */
public final class DhoToggleBinder {

    /** @id/switchButton_dho_la —— 布局变动后需重新核对（见 AGENTS.md 坑 9） */
    public static final int ID_SWITCH_LA = 0x7f0a0bad;

    /** @id/switchButton_dho_afg */
    public static final int ID_SWITCH_AFG = 0x7f0a0bac;

    /** 开关文字数组，复用现有的 OFF/ON */
    private static final int SWITCH_TEXT_ARRAY = 0x7f03005c;

    private DhoToggleBinder() {
    }

    /** ViewHolder 构造时调用：绑定监听器 */
    public static void bind(View root) {
        if (root == null) {
            return;
        }
        Context ctx = root.getContext();

        SwitchButton la = root.findViewById(ID_SWITCH_LA);
        if (la != null) {
            la.setOnCheckedChangeListener(new OnToggle(ctx, true));
        }

        SwitchButton afg = root.findViewById(ID_SWITCH_AFG);
        if (afg != null) {
            afg.setOnCheckedChangeListener(new OnToggle(ctx, false));
        }
    }

    /** 页面刷新时调用：设置文字，并按已保存状态回填 */
    public static void refresh(Context ctx, View root) {
        if (ctx == null || root == null) {
            return;
        }

        SwitchButton la = root.findViewById(ID_SWITCH_LA);
        if (la != null) {
            ViewUtil.setSwitchButton(la);
            la.setChecked(DhoTogglePrefs.isLa(ctx));
        }

        SwitchButton afg = root.findViewById(ID_SWITCH_AFG);
        if (afg != null) {
            ViewUtil.setSwitchButton(afg);
            afg.setChecked(DhoTogglePrefs.isAfg(ctx));
        }
    }

    private static final class OnToggle implements CompoundButton.OnCheckedChangeListener {
        private final Context ctx;
        private final boolean isLa;

        OnToggle(Context ctx, boolean isLa) {
            this.ctx = ctx;
            this.isLa = isLa;
        }

        @Override
        public void onCheckedChanged(CompoundButton button, boolean checked) {
            // 只响应用户点击，忽略程序化 setChecked
            if (!button.isPressed()) {
                return;
            }
            if (isLa) {
                DhoTogglePrefs.saveLa(ctx, checked);
            } else {
                DhoTogglePrefs.saveAfg(ctx, checked);
            }
            DhoTogglePrefs.applyBar(ctx);
        }
    }
}
