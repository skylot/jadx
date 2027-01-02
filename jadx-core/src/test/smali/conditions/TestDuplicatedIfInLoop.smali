.class public Lconditions/TestDuplicatedIfInLoop;
.super Ljava/lang/Object;

.method private static native call(I)Z
.end method

.method public static test([II)I
    .registers 9
    array-length v0, p0
    const/4 v1, 0x0

    :loop
    if-ge v1, v0, :end
    aget v2, p0, v1
    rem-int/lit8 v3, v2, 0x4
    const/4 v4, 0x7
    const/4 v5, 0x1
    if-ne v3, v5, :check
    const/4 v6, 0x6
    invoke-static {v6}, Lconditions/TestDuplicatedIfInLoop;->call(I)Z
    move-result v6
    if-nez v6, :next
    invoke-static {v4}, Lconditions/TestDuplicatedIfInLoop;->call(I)Z
    if-eq v3, v5, :skip
    const/16 v6, 0x8
    invoke-static {v6}, Lconditions/TestDuplicatedIfInLoop;->call(I)Z
    move-result v6
    if-nez v6, :next

    :skip
    const/16 v6, 0xa
    invoke-static {v6}, Lconditions/TestDuplicatedIfInLoop;->call(I)Z

    :check
    if-nez v3, :next
    const/16 v3, 0x9
    invoke-static {v3}, Lconditions/TestDuplicatedIfInLoop;->call(I)Z
    move-result v3
    if-eqz v3, :next
    rem-int/lit8 v2, v2, 0x5
    if-nez v2, :not_zero
    add-int/2addr p1, v4
    return p1

    :not_zero
    if-eq v2, v5, :end
    add-int/lit8 p1, p1, 0x4

    :next
    add-int/lit8 v1, v1, 0x1
    goto :loop

    :end
    return p1
.end method
