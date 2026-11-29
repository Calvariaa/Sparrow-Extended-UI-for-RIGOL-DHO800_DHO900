package com.rigol.scope.views;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.rigol.scope.views.baseview.BasePopupView;

import java.util.List;

/**
 * DHO Actions 面板：显示可启动的应用图标网格（6 列）。
 */
public class DhoActionsPopupView extends BasePopupView implements View.OnClickListener {

    private static final int COLS = 6;
    private static final int ITEM_W = 100;
    private static final int ITEM_H = 120;
    private static final int ICON_SIZE = 80;

    private View rootView;

    public DhoActionsPopupView() {
        super(0x7f0d014f);
        LayoutInflater inflater = LayoutInflater.from(context);
        rootView = inflater.inflate(0x7f0d014f, null);
        setContentView(rootView);
        setWidth(640);
        setHeight(480);
        this.gravity = Gravity.CENTER;
        loadApps();
    }

    private void loadApps() {
        if (rootView == null) {
            return;
        }
        LinearLayout container = rootView.findViewById(0x7f0a0ba8);
        if (container == null) {
            return;
        }
        Context ctx = context;
        PackageManager pm = ctx.getPackageManager();
        if (pm == null) {
            return;
        }

        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(intent, 0);
        if (apps == null || apps.isEmpty()) {
            return;
        }

        container.removeAllViews();
        container.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLS == 0) {
                row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        COLS * ITEM_W,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                container.addView(row);
            }
            if (row == null) {
                continue;
            }
            ResolveInfo ri = apps.get(i);
            if (ri == null || ri.activityInfo == null) {
                continue;
            }
            String pkg = ri.activityInfo.packageName;
            Drawable icon = ri.loadIcon(pm);
            CharSequence label = ri.loadLabel(pm);

            LinearLayout cell = new LinearLayout(ctx);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams cellLp =
                    new LinearLayout.LayoutParams(ITEM_W, ITEM_H);
            cell.setLayoutParams(cellLp);

            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ivLp =
                    new LinearLayout.LayoutParams(ICON_SIZE, ICON_SIZE);
            iv.setLayoutParams(ivLp);
            cell.addView(iv);

            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextSize(15);
            tv.setTextColor(0xFFFFFFFF);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tvLp =
                    new LinearLayout.LayoutParams(ITEM_W - 8, ViewGroup.LayoutParams.WRAP_CONTENT);
            tv.setLayoutParams(tvLp);
            cell.addView(tv);

            cell.setTag(pkg);
            cell.setOnClickListener(this);
            row.addView(cell);
        }
    }

    @Override
    public void onClick(View v) {
        Object tag = v.getTag();
        if (!(tag instanceof String)) {
            return;
        }
        String pkg = (String) tag;
        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) {
                return;
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(launch);
            dismiss();
        } catch (Exception ignored) {
        }
    }
}
