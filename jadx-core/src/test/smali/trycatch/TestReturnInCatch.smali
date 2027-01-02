.class public Ltrycatch/TestReturnInCatch;
.super Ljava/lang/Object;

.method public static test([Ljava/lang/String;)I
    .registers 6

    array-length v0, p0
    const/4 v1, 0x0
    const/4 v2, 0x0

    :loop
    if-ge v1, v0, :loop_end
    aget-object v3, p0, v1

    :try_start
    invoke-static {v3}, Ljava/lang/Integer;->parseInt(Ljava/lang/String;)I
    move-result v3
    :try_end
    .catch Ljava/lang/NumberFormatException; {:try_start .. :try_end} :return_sum

    if-ltz v3, :return_sum
    const/16 v4, 0xff
    if-gt v3, v4, :return_sum

    add-int/2addr v2, v3
    add-int/lit8 v1, v1, 0x1
    goto :loop

    :return_sum
    return v2

    :loop_end
    neg-int p0, v2
    return p0
.end method

.method public static testVoid([Ljava/lang/String;)V
    .registers 5

    array-length v0, p0
    const/4 v1, 0x0
    const/4 v2, 0x0

    :loop
    if-ge v1, v0, :use_sum
    aget-object v3, p0, v1

    :try_start
    invoke-static {v3}, Ljava/lang/Integer;->parseInt(Ljava/lang/String;)I
    move-result v3
    :try_end
    .catch Ljava/lang/NumberFormatException; {:try_start .. :try_end} :use_sum

    add-int/2addr v2, v3
    add-int/lit8 v1, v1, 0x1
    goto :loop

    :use_sum
    invoke-static {v2}, Ltrycatch/TestReturnInCatch;->use(I)V
    return-void
.end method

.method public static testTernary(Ljava/lang/String;I)Z
    .registers 4

    const/4 v0, 0x0

    :try_start
    invoke-static {p0}, Ljava/lang/Integer;->parseInt(Ljava/lang/String;)I
    move-result v1
    :try_end
    .catch Ljava/lang/NumberFormatException; {:try_start .. :try_end} :return_false

    if-ltz v1, :return_false
    if-gt v1, p1, :return_false

    const/4 v0, 0x1
    return v0

    :return_false
    return v0
.end method

.method public static use(I)V
    .registers 1
    return-void
.end method
