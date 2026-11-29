package com.rigol.scope.utilities;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.view.View;

import com.blankj.utilcode.util.ActivityUtils;

/**
 * DHO 新增的两个开关（逻辑分析仪 / 任意波形发生器）的状态持久化，
 * 以及底栏 D 区 / G 区可见性联动。
 *
 * 可见性通过 Activity 根视图按 ID 查找，不依赖 Fragment 引用。
 */
public final class DhoTogglePrefs {

    private static final String PREF_NAME = "dho_actions_pref";
    private static final String KEY_LA = "enable_la";
    private static final String KEY_AFG = "enable_afg";

    /** @id/vertical_d —— 逻辑分析仪（数字通道 D0~D15） */
    private static final int ID_VERTICAL_D = 0x7f0a0ae3;

    /** @id/vertical_g —— 任意波形发生器 */
    private static final int ID_VERTICAL_G = 0x7f0a0ae7;

    private DhoTogglePrefs() {
    }

    // ---------------------------------------------------------------- state

    public static boolean isLa(Context ctx) {
        return prefs(ctx).getBoolean(KEY_LA, false);
    }

    public static boolean isAfg(Context ctx) {
        return prefs(ctx).getBoolean(KEY_AFG, false);
    }

    public static void saveLa(Context ctx, boolean value) {
        prefs(ctx).edit().putBoolean(KEY_LA, value).apply();
    }

    public static void saveAfg(Context ctx, boolean value) {
        prefs(ctx).edit().putBoolean(KEY_AFG, value).apply();
    }

    // ------------------------------------------------------------ visibility

    /** 按已保存状态刷新底栏 D / G 区可见性 */
    public static void applyBar(Context ctx) {
        if (ctx == null) {
            return;
        }
        Activity activity = findActivity(ctx);
        if (activity == null) {
            return;
        }
        View decor = activity.getWindow().getDecorView();
        if (decor == null) {
            return;
        }

        View d = decor.findViewById(ID_VERTICAL_D);
        if (d != null) {
            d.setVisibility(isLa(ctx) ? View.VISIBLE : View.GONE);
        }

        View g = decor.findViewById(ID_VERTICAL_G);
        if (g != null) {
            g.setVisibility(isAfg(ctx) ? View.VISIBLE : View.GONE);
        }
    }

    private static Activity findActivity(Context ctx) {
        Context c = ctx;
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) {
                return (Activity) c;
            }
            c = ((ContextWrapper) c).getBaseContext();
        }
        try {
            return ActivityUtils.getTopActivity();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }
}
