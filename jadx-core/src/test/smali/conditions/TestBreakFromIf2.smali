.class public Lconditions/TestBreakFromIf2;
.super Ljava/lang/Object;

.method public static call(I)V
    .registers 1
    return-void
.end method

.method public static test(IZ)I
    .registers 4

    const/4 v1, 0x1
    if-eqz p1, :pos
    invoke-static {v1}, Lconditions/TestBreakFromIf2;->call(I)V
    goto :join

    :pos
    if-lez p0, :join
    invoke-static {p0}, Lconditions/TestBreakFromIf2;->call(I)V
    if-eq p0, v1, :case0
    const/4 v0, 0x2
    if-eq p0, v0, :case1
    const/4 v0, 0x5
    invoke-static {v0}, Lconditions/TestBreakFromIf2;->call(I)V
    goto :join

    :case0
    const/4 v0, 0x6
    invoke-static {v0}, Lconditions/TestBreakFromIf2;->call(I)V
    goto :next

    :case1
    const/4 v0, 0x7
    invoke-static {v0}, Lconditions/TestBreakFromIf2;->call(I)V

    :next
    const/16 v0, 0x8
    invoke-static {v0}, Lconditions/TestBreakFromIf2;->call(I)V

    :join
    const/16 v0, 0x9
    invoke-static {v0}, Lconditions/TestBreakFromIf2;->call(I)V
    return v1
.end method
