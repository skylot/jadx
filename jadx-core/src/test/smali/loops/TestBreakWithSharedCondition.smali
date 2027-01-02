.class public Lloops/TestBreakWithSharedCondition;
.super Ljava/lang/Object;

.method public static test([I[II)Z
    .registers 9

    const/4 v1, 0x0
    array-length v0, p0
    add-int/lit8 v0, v0, -0x1
    if-ltz v0, :ret
    move v2, v1

    :loop
    aget v3, p0, v2
    if-eqz v3, :next
    move v4, v1

    :inner
    if-ge v4, v3, :inner_end
    if-gez p2, :inner_next
    aget v5, p1, v4
    if-ne v5, p2, :inner_next
    const/4 p0, 0x1
    return p0

    :inner_next
    add-int/lit8 v4, v4, 0x1
    goto :inner

    :inner_end
    const/16 v5, 0x8
    if-ne v3, v5, :ret

    :next
    if-eq v2, v0, :ret
    add-int/lit8 v2, v2, 0x1
    goto :loop

    :ret
    return v1
.end method
