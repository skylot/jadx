.class public Ltrycatch/TestTryVarInHandler6;
.super Ljava/lang/Object;

.method public static test()V
    .registers 5

    const/4 v0, 0x0

    :try_start_0
    invoke-static {}, Ltrycatch/TestTryVarInHandler6;->open()Ljava/io/BufferedReader;
    move-result-object v1
    :try_end_0
    .catch Ljava/io/IOException; {:try_start_0 .. :try_end_0} :catch_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    :try_start_1
    invoke-virtual {v1}, Ljava/io/BufferedReader;->readLine()Ljava/lang/String;
    move-result-object v2

    :goto_0
    if-eqz v2, :cond_0

    const-string v3, "x"
    invoke-virtual {v2, v3}, Ljava/lang/String;->split(Ljava/lang/String;)[Ljava/lang/String;
    move-result-object v2

    # register is reused in loop
    array-length v3, v2
    const/4 v0, 0x2
    if-gt v3, v0, :cond_2

    const/4 v0, 0x1
    aget-object v0, v2, v0
    invoke-static {v0}, Ljava/lang/Float;->parseFloat(Ljava/lang/String;)F
    move-result v0
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler6;->add(F)V
    goto :goto_4

    :cond_2
    array-length v3, v2
    new-array v0, v3, [F
    invoke-static {v0}, Ltrycatch/TestTryVarInHandler6;->add([F)V

    :goto_4
    invoke-virtual {v1}, Ljava/io/BufferedReader;->readLine()Ljava/lang/String;
    move-result-object v2
    :try_end_1
    .catch Ljava/io/IOException; {:try_start_1 .. :try_end_1} :catch_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_1

    goto :goto_0

    :cond_0
    :try_start_2
    invoke-virtual {v1}, Ljava/io/BufferedReader;->close()V
    :try_end_2
    .catch Ljava/io/IOException; {:try_start_2 .. :try_end_2} :catch_2
    goto :goto_2

    :catchall_1
    move-exception v2
    move-object v0, v1
    goto :goto_3

    :catch_1
    move-exception v2
    move-object v0, v1
    goto :goto_1

    :catchall_0
    move-exception v2
    goto :goto_3

    :catch_0
    move-exception v2

    :goto_1
    :try_start_3
    invoke-static {v2}, Ltrycatch/TestTryVarInHandler6;->log(Ljava/lang/Throwable;)V
    :try_end_3
    .catchall {:try_start_3 .. :try_end_3} :catchall_0

    if-eqz v0, :goto_2
    :try_start_4
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_4
    .catch Ljava/io/IOException; {:try_start_4 .. :try_end_4} :catch_2
    goto :goto_2

    :catch_2
    move-exception v2
    invoke-static {v2}, Ltrycatch/TestTryVarInHandler6;->log(Ljava/lang/Throwable;)V

    :goto_2
    return-void

    :goto_3
    if-eqz v0, :cond_1
    :try_start_5
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_5
    .catch Ljava/io/IOException; {:try_start_5 .. :try_end_5} :catch_3
    goto :cond_1

    :catch_3
    move-exception v3
    invoke-static {v3}, Ltrycatch/TestTryVarInHandler6;->log(Ljava/lang/Throwable;)V

    :cond_1
    throw v2
.end method

.method private static open()Ljava/io/BufferedReader;
    .registers 1
    const/4 v0, 0x0
    return-object v0
.end method

.method private static add(F)V
    .registers 1
    return-void
.end method

.method private static add([F)V
    .registers 1
    return-void
.end method

.method private static log(Ljava/lang/Throwable;)V
    .registers 1
    return-void
.end method
