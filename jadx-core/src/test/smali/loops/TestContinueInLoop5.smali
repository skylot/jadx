.class public Lloops/TestContinueInLoop5;
.super Ljava/lang/Object;


.method public static test(II)I
    .registers 7
    const/4 v1, 0x0

    :goto_1
    if-ge v1, p0, :cond_34
    add-int/lit8 v2, p1, 0x9
    rem-int/lit8 v3, v1, 0x3
    if-eqz v3, :cond_1e
    const/4 v4, 0x1
    if-ne v3, v4, :cond_20
    rem-int/lit8 v3, v2, 0x5
    if-eqz v3, :cond_19
    rem-int/lit8 v3, v2, 0x7
    if-nez v3, :cond_1b
    sget-object p1, Ljava/lang/System;->out:Ljava/io/PrintStream;
    invoke-virtual {p1, v2}, Ljava/io/PrintStream;->println(I)V

    :cond_19
    :goto_19
    move p1, v2
    goto :goto_31

    :cond_1b
    add-int/lit8 p1, p1, 0x5d
    return p1

    :cond_1e
    add-int/lit8 v2, p1, 0xa

    :cond_20
    const/4 p1, 0x0

    :goto_21
    const/4 v3, 0x4
    if-ge p1, v3, :cond_2e
    add-int/lit8 v2, v2, 0x3
    rem-int/lit8 v3, v2, 0xb
    if-nez v3, :cond_2b
    return v2

    :cond_2b
    add-int/lit8 p1, p1, 0x1
    goto :goto_21

    :cond_2e
    add-int/lit8 v2, v2, 0x5
    goto :goto_19

    :goto_31
    add-int/lit8 v1, v1, 0x1
    goto :goto_1

    :cond_34
    return p1
.end method
