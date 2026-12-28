.class public final Linline/State;
.super Ljava/lang/Object;

.field public final a:Ljava/lang/Object;
.field public final b:Ljava/lang/Object;

.method public constructor <init>(Ljava/lang/Object;Ljava/lang/Object;)V
    .registers 3
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Linline/State;->a:Ljava/lang/Object;
    iput-object p2, p0, Linline/State;->b:Ljava/lang/Object;
    return-void
.end method

.method public final copy(Ljava/lang/Object;Ljava/lang/Object;)Linline/State;
    .registers 4
    new-instance v0, Linline/State;
    invoke-direct {v0, p1, p2}, Linline/State;-><init>(Ljava/lang/Object;Ljava/lang/Object;)V
    return-object v0
.end method

.method public static synthetic copy$default(Linline/State;Ljava/lang/Object;Ljava/lang/Object;I)Linline/State;
    .registers 7
    and-int/lit8 v0, p3, 0x1
    if-eqz v0, :else_a
    iget-object v0, p0, Linline/State;->a:Ljava/lang/Object;
    goto :end_a
    :else_a
    move-object v0, p1
    :end_a
    and-int/lit8 v1, p3, 0x2
    if-eqz v1, :else_b
    iget-object v1, p0, Linline/State;->b:Ljava/lang/Object;
    goto :end_b
    :else_b
    move-object v1, p2
    :end_b
    invoke-virtual {p0, v0, v1}, Linline/State;->copy(Ljava/lang/Object;Ljava/lang/Object;)Linline/State;
    move-result-object v0
    return-object v0
.end method
