.class public Ltrycatch/TestTryCatchFinally23;
.super Ljava/lang/Object;

.field private field:Ljava/lang/Runnable;

.method private body()V
    .registers 1
    return-void
.end method

.method public test()V
    .registers 4
    const/4 v0, 0x0
    :try_start_0
    invoke-direct {p0}, Ltrycatch/TestTryCatchFinally23;->body()V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    iget-object v1, p0, Ltrycatch/TestTryCatchFinally23;->field:Ljava/lang/Runnable;
    if-eqz v1, :cond_0
    invoke-interface {v1}, Ljava/lang/Runnable;->run()V
    iput-object v0, p0, Ltrycatch/TestTryCatchFinally23;->field:Ljava/lang/Runnable;
    :cond_0
    return-void

    :catchall_0
    move-exception v1
    iget-object v2, p0, Ltrycatch/TestTryCatchFinally23;->field:Ljava/lang/Runnable;
    if-eqz v2, :cond_1
    iget-object v2, p0, Ltrycatch/TestTryCatchFinally23;->field:Ljava/lang/Runnable;
    invoke-interface {v2}, Ljava/lang/Runnable;->run()V
    iput-object v0, p0, Ltrycatch/TestTryCatchFinally23;->field:Ljava/lang/Runnable;
    :cond_1
    throw v1
.end method
