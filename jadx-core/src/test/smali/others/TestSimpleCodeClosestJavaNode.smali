.class public Lothers/TestSimpleCodeClosestJavaNode;
.super Ljava/lang/Object;

.method public static loop(I)V
    .registers 1
    :loop
    if-lez p0, :done
    add-int/lit8 p0, p0, -0x1
    invoke-static {}, Lothers/TestSimpleCodeClosestJavaNode;->tick()V
    goto :loop
    :done
    return-void
.end method

.method public static tick()V
    .registers 0
    return-void
.end method
