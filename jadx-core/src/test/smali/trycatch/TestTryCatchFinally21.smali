.class public Ltrycatch/TestTryCatchFinally21;
.super Ljava/lang/Object;

.field private state:I

.method public test()I
    .registers 2

    :try_start_0
    invoke-static {}, Ltrycatch/TestTryCatchFinally21;->read()V
    iget p0, p0, Ltrycatch/TestTryCatchFinally21;->state:I
    :try_end_0
    .catch Ljava/lang/NullPointerException; {:try_start_0 .. :try_end_0} :catch_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    invoke-static {}, Ltrycatch/TestTryCatchFinally21;->close()V
    goto :goto_0

    :catch_0
    :try_start_1
    invoke-static {}, Ltrycatch/TestTryCatchFinally21;->log()V
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    invoke-static {}, Ltrycatch/TestTryCatchFinally21;->close()V
    const/4 p0, 0x0

    :goto_0
    return p0

    :catchall_0
    move-exception p0
    invoke-static {}, Ltrycatch/TestTryCatchFinally21;->close()V
    throw p0
.end method

.method private static read()V
    .registers 0
    return-void
.end method

.method private static log()V
    .registers 0
    return-void
.end method

.method private static close()V
    .registers 0
    return-void
.end method
