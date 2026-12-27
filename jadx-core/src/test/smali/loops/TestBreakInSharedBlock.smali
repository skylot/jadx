.class public Lloops/TestBreakInSharedBlock;
.super Ljava/lang/Object;

.method public test([II)I
    .registers 8
    array-length p0, p1
    new-array p0, p0, [I
    const/4 v0, 0x0
    move v1, v0
    move v2, v1

    :goto_6
    array-length v3, p1
    if-eq v1, v3, :cond_26
    aget v3, p1, v1
    const/16 v4, 0xa
    if-le v3, v4, :cond_1c
    move v4, v0

    :goto_10
    if-eq v4, v3, :cond_23
    if-ne v4, p2, :cond_19
    add-int/lit8 v4, v2, 0x1
    aput v3, p0, v2
    goto :goto_22

    :cond_19
    add-int/lit8 v4, v4, 0x1
    goto :goto_10

    :cond_1c
    if-ne v3, p2, :cond_23
    add-int/lit8 v4, v2, 0x1
    aput v3, p0, v2

    :goto_22
    move v2, v4

    :cond_23
    add-int/lit8 v1, v1, 0x1
    goto :goto_6

    :cond_26
    return v2
.end method
