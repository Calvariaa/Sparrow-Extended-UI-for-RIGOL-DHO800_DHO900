.class public Lcom/rigol/scope/adapters/UtilitySetupSettingAdapter$BaseSettingViewHolder;
.super Landroidx/recyclerview/widget/RecyclerView$ViewHolder;
.source "UtilitySetupSettingAdapter.java"


# annotations
.annotation system Ldalvik/annotation/EnclosingClass;
    value = Lcom/rigol/scope/adapters/UtilitySetupSettingAdapter;
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x9
    name = "BaseSettingViewHolder"
.end annotation


# direct methods
.method public constructor <init>(Lcom/rigol/scope/databinding/AdapterUtilityBasesettingBinding;)V
    .locals 2

    .line 543
    invoke-virtual {p1}, Lcom/rigol/scope/databinding/AdapterUtilityBasesettingBinding;->getRoot()Landroid/view/View;

    move-result-object p1

    invoke-direct {p0, p1}, Landroidx/recyclerview/widget/RecyclerView$ViewHolder;-><init>(Landroid/view/View;)V

    # 初始化 DHO 新增的两个开关（样式 + 状态 + 监听）
    invoke-virtual {p1}, Landroid/view/View;->getContext()Landroid/content/Context;

    move-result-object v0

    invoke-static {v0, p1}, Lcom/rigol/scope/utilities/DhoToggleBinder;->refresh(Landroid/content/Context;Landroid/view/View;)V

    invoke-static {p1}, Lcom/rigol/scope/utilities/DhoToggleBinder;->bind(Landroid/view/View;)V

    return-void
.end method
