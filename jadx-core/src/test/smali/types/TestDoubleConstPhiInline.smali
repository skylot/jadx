.class public Ltypes/TestDoubleConstPhiInline;
.super Ljava/lang/Object;


.method public constructor <init>()V
    .registers 1

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

# original code of com.android.internal.graphics.ColorUtils.RGBToXYZ from Android framework.jar
.method public static RGBToXYZ(III[D)V
    .registers 29
    .param p0, "r"    # I
    .param p1, "g"    # I
    .param p2, "b"    # I
    .param p3, "outXyz"    # [D

    .line 455
    move-object/from16 v0, p3

    array-length v1, v0

    const/4 v2, 0x3

    if-ne v1, v2, :cond_b7

    .line 459
    move/from16 v1, p0

    int-to-double v2, v1

    const-wide v4, 0x406fe00000000000L    # 255.0

    div-double/2addr v2, v4

    .line 460
    .local v2, "sr":D
    const-wide v6, 0x3fa4b5dcc63f1412L    # 0.04045

    cmpg-double v8, v2, v6

    const-wide v9, 0x4029d70a3d70a3d7L    # 12.92

    const-wide v11, 0x4003333333333333L    # 2.4

    const-wide v13, 0x3ff0e147ae147ae1L    # 1.055

    const-wide v15, 0x3fac28f5c28f5c29L    # 0.055

    if-gez v8, :cond_31

    div-double v17, v2, v9

    move-wide/from16 v19, v4

    goto :goto_3b

    :cond_31
    add-double v17, v2, v15

    move-wide/from16 v19, v4

    div-double v4, v17, v13

    invoke-static {v4, v5, v11, v12}, Ljava/lang/Math;->pow(DD)D

    move-result-wide v17

    .line 461
    .end local v2    # "sr":D
    .local v17, "sr":D
    :goto_3b
    move/from16 v2, p1

    int-to-double v3, v2

    div-double v3, v3, v19

    .line 462
    .local v3, "sg":D
    cmpg-double v5, v3, v6

    if-gez v5, :cond_49

    div-double v21, v3, v9

    move-wide/from16 v23, v6

    goto :goto_53

    :cond_49
    add-double v21, v3, v15

    move-wide/from16 v23, v6

    div-double v6, v21, v13

    invoke-static {v6, v7, v11, v12}, Ljava/lang/Math;->pow(DD)D

    move-result-wide v21

    .line 463
    .end local v3    # "sg":D
    .local v21, "sg":D
    :goto_53
    move/from16 v3, p2

    int-to-double v4, v3

    div-double v4, v4, v19

    .line 464
    .local v4, "sb":D
    cmpg-double v6, v4, v23

    if-gez v6, :cond_5f

    div-double v6, v4, v9

    goto :goto_66

    :cond_5f
    add-double/2addr v15, v4

    div-double v6, v15, v13

    invoke-static {v6, v7, v11, v12}, Ljava/lang/Math;->pow(DD)D

    move-result-wide v6

    .line 466
    .end local v4    # "sb":D
    .local v6, "sb":D
    :goto_66
    const-wide v4, 0x3fda64c2f837b4a2L    # 0.4124

    mul-double v4, v4, v17

    const-wide v8, 0x3fd6e2eb1c432ca5L    # 0.3576

    mul-double v8, v8, v21

    add-double/2addr v4, v8

    const-wide v8, 0x3fc71a9fbe76c8b4L    # 0.1805

    mul-double/2addr v8, v6

    add-double/2addr v4, v8

    const-wide/high16 v8, 0x4059000000000000L    # 100.0

    mul-double/2addr v4, v8

    const/4 v10, 0x0

    aput-wide v4, v0, v10

    .line 467
    const-wide v4, 0x3fcb367a0f9096bcL    # 0.2126

    mul-double v4, v4, v17

    const-wide v10, 0x3fe6e2eb1c432ca5L    # 0.7152

    mul-double v10, v10, v21

    add-double/2addr v4, v10

    const-wide v10, 0x3fb27bb2fec56d5dL    # 0.0722

    mul-double/2addr v10, v6

    add-double/2addr v4, v10

    mul-double/2addr v4, v8

    const/4 v10, 0x1

    aput-wide v4, v0, v10

    .line 468
    const-wide v4, 0x3f93c36113404ea5L    # 0.0193

    mul-double v4, v4, v17

    const-wide v10, 0x3fbe83e425aee632L    # 0.1192

    mul-double v10, v10, v21

    add-double/2addr v4, v10

    const-wide v10, 0x3fee6a7ef9db22d1L    # 0.9505

    mul-double/2addr v10, v6

    add-double/2addr v4, v10

    mul-double/2addr v4, v8

    const/4 v8, 0x2

    aput-wide v4, v0, v8

    .line 469
    return-void

    .line 456
    .end local v6    # "sb":D
    .end local v17    # "sr":D
    .end local v21    # "sg":D
    :cond_b7
    move/from16 v1, p0

    move/from16 v2, p1

    move/from16 v3, p2

    new-instance v4, Ljava/lang/IllegalArgumentException;

    const-string v5, "outXyz must have a length of 3."

    invoke-direct {v4, v5}, Ljava/lang/IllegalArgumentException;-><init>(Ljava/lang/String;)V

    throw v4
.end method

.method private static verify(IIIDDD)V
    .registers 16

    const/4 v0, 0x3

    new-array v0, v0, [D

    invoke-static {p0, p1, p2, v0}, Ltypes/TestDoubleConstPhiInline;->RGBToXYZ(III[D)V

    const/4 v1, 0x0

    aget-wide v2, v0, v1

    sub-double/2addr v2, p3

    invoke-static {v2, v3}, Ljava/lang/Math;->abs(D)D

    move-result-wide p3

    const/4 v2, 0x2

    const/4 v3, 0x1

    const-wide v4, 0x3e112e0be826d695L    # 1.0E-9

    cmpl-double v6, p3, v4

    if-gtz v6, :cond_30

    aget-wide p3, v0, v3

    sub-double/2addr p3, p5

    invoke-static {p3, p4}, Ljava/lang/Math;->abs(D)D

    move-result-wide p3

    cmpl-double p5, p3, v4

    if-gtz p5, :cond_30

    aget-wide p3, v0, v2

    sub-double/2addr p3, p7

    invoke-static {p3, p4}, Ljava/lang/Math;->abs(D)D

    move-result-wide p3

    cmpl-double p5, p3, v4

    if-gtz p5, :cond_30

    return-void

    :cond_30
    new-instance p3, Ljava/lang/AssertionError;

    new-instance p4, Ljava/lang/StringBuilder;

    invoke-direct {p4}, Ljava/lang/StringBuilder;-><init>()V

    const-string p5, "Wrong result for ("

    invoke-virtual {p4, p5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p4

    invoke-virtual {p4, p0}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object p0

    const-string p4, ", "

    invoke-virtual {p0, p4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0, p1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0, p4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0, p2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object p0

    const-string p1, "): "

    invoke-virtual {p0, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    aget-wide p1, v0, v1

    invoke-virtual {p0, p1, p2}, Ljava/lang/StringBuilder;->append(D)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0, p4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    aget-wide p1, v0, v3

    invoke-virtual {p0, p1, p2}, Ljava/lang/StringBuilder;->append(D)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0, p4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    aget-wide p1, v0, v2

    invoke-virtual {p0, p1, p2}, Ljava/lang/StringBuilder;->append(D)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p0

    invoke-direct {p3, p0}, Ljava/lang/AssertionError;-><init>(Ljava/lang/Object;)V

    throw p3
.end method

.method public check()V
    .registers 19

    const-wide/16 v5, 0x0

    const-wide/16 v7, 0x0

    const/4 v0, 0x0

    const/4 v1, 0x0

    const/4 v2, 0x0

    const-wide/16 v3, 0x0

    invoke-static/range {v0 .. v8}, Ltypes/TestDoubleConstPhiInline;->verify(IIIDDD)V

    const-wide/high16 v14, 0x4059000000000000L    # 100.0

    const-wide v16, 0x405b399999999999L    # 108.89999999999999

    const/16 v9, 0xff

    const/16 v10, 0xff

    const/16 v11, 0xff

    const-wide v12, 0x4057c33333333333L    # 95.05

    invoke-static/range {v9 .. v17}, Ltypes/TestDoubleConstPhiInline;->verify(IIIDDD)V

    const-wide v5, 0x404259634d68ca1bL    # 36.69834296814607

    const-wide v7, 0x401203216aa03306L    # 4.503057161357679

    const/16 v0, 0xff

    const/16 v1, 0x80

    const-wide v3, 0x40487ac62195acbcL    # 48.95917148407304

    invoke-static/range {v0 .. v8}, Ltypes/TestDoubleConstPhiInline;->verify(IIIDDD)V

    const-wide v14, 0x4044ae2636ce28d1L    # 41.360541201270856

    const-wide v16, 0x401c96e04eeeff41L    # 7.147340043389534

    const/4 v9, 0x5

    const/16 v10, 0xc8

    const/16 v11, 0x9

    const-wide v12, 0x4034c423d550ee2aL    # 20.766171772249585

    invoke-static/range {v9 .. v17}, Ltypes/TestDoubleConstPhiInline;->verify(IIIDDD)V

    const-wide v5, 0x401cd2f21b0febf2L    # 7.206001684996396

    const-wide v7, 0x4056ba4e1611381aL    # 90.91101600343282

    const/16 v0, 0xa

    const/16 v1, 0xb

    const/16 v2, 0xfa

    const-wide v3, 0x4031800adb887846L    # 17.500165673082186

    invoke-static/range {v0 .. v8}, Ltypes/TestDoubleConstPhiInline;->verify(IIIDDD)V

    const/4 v0, 0x2

    :try_start_67
    new-array v0, v0, [D

    const/4 v1, 0x0

    invoke-static {v1, v1, v1, v0}, Ltypes/TestDoubleConstPhiInline;->RGBToXYZ(III[D)V

    new-instance v0, Ljava/lang/AssertionError;

    const-string v1, "IllegalArgumentException expected"

    invoke-direct {v0, v1}, Ljava/lang/AssertionError;-><init>(Ljava/lang/Object;)V

    throw v0
    :try_end_75
    .catch Ljava/lang/IllegalArgumentException; {:try_start_67 .. :try_end_75} :catch_75

    :catch_75
    move-exception v0

    return-void
.end method
