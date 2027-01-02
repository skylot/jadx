.class public Lloops/TestMultiEntryLoop3;
.super Ljava/lang/Object;

.method public static test(II)I
    .registers 5

    const/4 v0, 0x0
    if-eqz p0, :start
    const/4 v1, 0x1
    if-eq p0, v1, :resume
    const/4 v2, 0x2
    if-eq p0, v2, :last
    const/4 v0, -0x1
    return v0

    :start
    invoke-static {v0}, Lloops/TestMultiEntryLoop3;->use(I)Z
    move-result v1
    if-eqz v1, :resume
    return p0

    :resume
    add-int/lit8 v0, v0, 0x1
    if-eq v0, p1, :end
    invoke-static {}, Lloops/TestMultiEntryLoop3;->find()Z
    move-result v1
    if-eqz v1, :end
    goto :start

    :end
    invoke-static {v0}, Lloops/TestMultiEntryLoop3;->use(I)Z
    move-result v1
    if-eqz v1, :last
    return p0

    :last
    return v0
.end method

.method private static use(I)Z
    .registers 1
    const/4 p0, 0x0
    return p0
.end method

.method private static find()Z
    .registers 1
    const/4 v0, 0x0
    return v0
.end method
