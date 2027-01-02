.class public Lconditions/TestBreakFromIf3;
.super Ljava/lang/Object;

.method public static call(I)I
    .registers 1
    return p0
.end method

.method public static test(II)I
    .registers 5

    const/4 v0, 0x0
    const/4 v1, 0x1

    if-eqz p0, :case0
    if-eq p0, v1, :case1
    return v0

    :case1
    if-lez p1, :default
    const/4 v2, 0x4
    invoke-static {v2}, Lconditions/TestBreakFromIf3;->call(I)I
    move-result v2
    goto :next

    :case0
    const/4 v2, 0x6
    invoke-static {v2}, Lconditions/TestBreakFromIf3;->call(I)I

    :default
    move v2, p1

    :next
    invoke-static {v2}, Lconditions/TestBreakFromIf3;->call(I)I

    return v0
.end method
