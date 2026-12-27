.class public Lconditions/TestBreakFromIf;
.super Ljava/lang/Object;

.method public static call(I)V
    .registers 1
    return-void
.end method

.method public static test(I)I
    .registers 3

    const/4 v0, 0x0
    const/4 v1, 0x1
    if-eqz p0, :case0
    if-eq p0, v1, :case1
    goto :end

    :case0
    invoke-static {v0}, Lconditions/TestBreakFromIf;->call(I)V
    const/4 v0, 0x1

    :case1
    invoke-static {v1}, Lconditions/TestBreakFromIf;->call(I)V
    add-int/lit8 v0, v0, 0x1

    :end
    const/4 v1, 0x2
    invoke-static {v1}, Lconditions/TestBreakFromIf;->call(I)V
    return v0
.end method
