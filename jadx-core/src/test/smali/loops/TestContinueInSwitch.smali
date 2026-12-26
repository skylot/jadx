.class public Lloops/TestContinueInSwitch;
.super Ljava/lang/Object;

.method public static test([I)I
    .registers 9
    const/4 v0, 0x0
    const/4 v1, 0x0
    const/4 v2, 0x0
    const/4 v3, 0x0

    :goto_4
    array-length v4, p0
    const/16 v5, 0x3e8
    if-ge v0, v4, :cond_6b
    aget v4, p0, v0
    const/16 v6, 0x84
    if-eq v4, v6, :cond_64
    const/16 v7, 0xc0
    if-eq v4, v7, :cond_61
    const/16 v7, 0xc1
    if-eq v4, v7, :cond_61
    const/16 v7, 0xc4
    if-eq v4, v7, :cond_4c
    const/16 v6, 0xc5
    if-eq v4, v6, :cond_66
    const/16 v6, 0xfd
    if-eq v4, v6, :cond_49
    const/16 v6, 0xfe
    if-eq v4, v6, :cond_46
    packed-switch v4, :pswitch_data_72
    packed-switch v4, :pswitch_data_80
    if-le v4, v5, :cond_32
    add-int/lit8 v1, v1, 0x7
    goto :goto_68

    :cond_32
    if-gez v4, :cond_68
    add-int/lit8 v3, v3, 0x7
    goto :goto_68

    :pswitch_37
    add-int/lit8 v1, v1, 0x9
    goto :goto_68

    :pswitch_3a
    add-int/2addr v3, v2
    goto :goto_68

    :pswitch_3c
    add-int/2addr v2, v1
    goto :goto_68

    :pswitch_3e
    add-int/2addr v1, v3
    goto :goto_68

    :pswitch_40
    add-int/lit8 v3, v3, 0x1
    goto :goto_68

    :pswitch_43
    add-int/lit8 v1, v1, 0x1
    goto :goto_68

    :cond_46
    add-int/lit8 v2, v2, 0x3c
    goto :goto_61

    :cond_49
    add-int/lit8 v1, v1, 0x32
    goto :goto_68

    :cond_4c
    add-int/lit8 v0, v0, 0x1
    aget v5, p0, v0
    if-ne v5, v6, :cond_57
    add-int/lit8 v1, v1, 0x1
    add-int/lit8 v2, v2, 0x2
    goto :goto_68

    :cond_57
    const/16 v6, 0xc8
    if-gt v5, v6, :cond_66
    sget-object v5, Ljava/lang/System;->out:Ljava/io/PrintStream;
    invoke-virtual {v5, v4}, Ljava/io/PrintStream;->println(I)V
    goto :goto_68

    :cond_61
    :goto_61
    add-int/lit8 v3, v3, 0x28
    goto :goto_68

    :cond_64
    add-int/lit8 v1, v1, 0x1

    :cond_66
    :pswitch_66
    add-int/lit8 v2, v2, 0x1

    :cond_68
    :goto_68
    add-int/lit8 v0, v0, 0x1
    goto :goto_4

    :cond_6b
    mul-int/lit16 v1, v1, 0x3e8
    mul-int/lit8 v2, v2, 0xa
    add-int/2addr v1, v2
    add-int/2addr v1, v3
    return v1

    :pswitch_data_72
    .packed-switch 0x10
        :pswitch_43
        :pswitch_66
        :pswitch_40
        :pswitch_40
        :pswitch_3e
    .end packed-switch

    :pswitch_data_80
    .packed-switch 0xa7
        :pswitch_3c
        :pswitch_3c
        :pswitch_3a
        :pswitch_37
        :pswitch_37
    .end packed-switch
.end method
