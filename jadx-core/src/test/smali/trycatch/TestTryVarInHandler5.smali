.class public Ltrycatch/TestTryVarInHandler5;
.super Ljava/lang/Object;

.method public static test(I)V
    .registers 4

    # register is reused in 'try'
    const/4 v0, -0x1
    const/4 v1, 0x0
    if-ne p0, v0, :end

    :try_start_0
    invoke-static {}, Ltrycatch/TestTryVarInHandler5;->open()Ljava/lang/String;
    move-result-object v0
    :try_end_0
    .catch Ljava/lang/IllegalStateException; {:try_start_0 .. :try_end_0} :catch_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    :try_start_1
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler5;->read(Ljava/lang/String;)V
    :try_end_1
    .catch Ljava/lang/IllegalStateException; {:try_start_1 .. :try_end_1} :catch_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_1

    if-eqz v0, :end
    :goto_close
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler5;->close(Ljava/lang/String;)V
    goto :end

    :catch_1
    move-exception v2
    goto :goto_catch

    :catch_0
    move-exception v2
    move-object v0, v1

    :goto_catch
    :try_start_2
    invoke-static {v2}, Ltrycatch/TestTryVarInHandler5;->log(Ljava/lang/Throwable;)V
    :try_end_2
    .catchall {:try_start_2 .. :try_end_2} :catchall_1

    if-eqz v0, :end
    goto :goto_close

    :catchall_1
    move-exception p0
    move-object v1, v0
    goto :goto_throw

    :catchall_0
    move-exception p0

    :goto_throw
    if-eqz v1, :cond_0
    invoke-static {v1}, Ltrycatch/TestTryVarInHandler5;->close(Ljava/lang/String;)V
    :cond_0
    throw p0

    :end
    return-void
.end method

.method private static open()Ljava/lang/String;
    .registers 1
    const-string v0, "res"
    return-object v0
.end method

.method private static read(Ljava/lang/String;)V
    .registers 1
    return-void
.end method

.method private static close(Ljava/lang/String;)V
    .registers 1
    return-void
.end method

.method private static log(Ljava/lang/Throwable;)V
    .registers 1
    return-void
.end method
