.class public Linline/TestSyntheticInlineTernary;
.super Ljava/lang/Object;

.method public static changeA(Linline/State;Ljava/lang/Object;)Linline/State;
    .registers 4
    const/4 v0, 0x0
    const/4 v1, 0x2
    invoke-static {p0, p1, v0, v1}, Linline/State;->copy$default(Linline/State;Ljava/lang/Object;Ljava/lang/Object;I)Linline/State;
    move-result-object p0
    return-object p0
.end method

.method public static changeB(Linline/State;Ljava/lang/Object;)Linline/State;
    .registers 4
    const/4 v0, 0x0
    const/4 v1, 0x1
    invoke-static {p0, v0, p1, v1}, Linline/State;->copy$default(Linline/State;Ljava/lang/Object;Ljava/lang/Object;I)Linline/State;
    move-result-object p0
    return-object p0
.end method
