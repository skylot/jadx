.class public Ltrycatch/TestTryVarInHandler4;
.super Ljava/lang/Object;

.field private count:I
.field private total:I

.method public test(I)I
    .registers 4

    invoke-static {p1}, Ltrycatch/TestTryVarInHandler4;->call(I)V

    :try_start_0
    const/4 v0, 0x1
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    const/4 v0, 0x2
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    :try_end_0
    .catch Ljava/lang/IllegalStateException; {:try_start_0 .. :try_end_0} :catch_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    invoke-static {p1}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    iget v0, p0, Ltrycatch/TestTryVarInHandler4;->count:I
    add-int/lit8 v0, v0, 0x1
    iput v0, p0, Ltrycatch/TestTryVarInHandler4;->count:I

    # register of 'this' is reused
    iget p0, p0, Ltrycatch/TestTryVarInHandler4;->total:I

    :goto_0
    return p0

    :catch_0
    const/4 v0, 0x3
    :try_start_1
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    invoke-static {p1}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    iget v0, p0, Ltrycatch/TestTryVarInHandler4;->count:I
    add-int/lit8 v0, v0, 0x1
    iput v0, p0, Ltrycatch/TestTryVarInHandler4;->count:I
    const/4 p0, 0x0
    goto :goto_0

    :catchall_0
    move-exception v0
    invoke-static {p1}, Ltrycatch/TestTryVarInHandler4;->call(I)V
    iget v1, p0, Ltrycatch/TestTryVarInHandler4;->count:I
    add-int/lit8 v1, v1, 0x1
    iput v1, p0, Ltrycatch/TestTryVarInHandler4;->count:I
    throw v0
.end method

.method private static call(I)V
    .registers 1
    return-void
.end method
