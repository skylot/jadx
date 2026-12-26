.class public Lvariables/TestUselessPhiMergedVar;
.super Ljava/lang/Object;

.method public constructor <init>()V
    .registers 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

# phi for 'v1' is not needed (same moves), but its result is used in the loop phi:
# while (count != 0) { tmp = a; a = b; b = tmp; }
.method public static swapInLoop(III)I
    .registers 5

    :loop
    if-eqz p2, :end
    add-int/lit8 p2, p2, -0x1
    rem-int/lit8 v0, p2, 0x3
    if-eqz v0, :else
    move v1, p0
    move p0, p1
    move p1, v1
    goto :loop

    :else
    move v1, p0
    move p0, p1
    move p1, v1
    goto :loop

    :end
    mul-int/lit8 p0, p0, 0x64
    add-int/2addr p0, p1
    return p0
.end method

# 'p0' is saved in 'v0' (same move in both branches), and changed before 'v0' usage
.method public static savedCopy(III)I
    .registers 5

    if-eqz p2, :else
    invoke-static {p0}, Lvariables/TestUselessPhiMergedVar;->use(I)V
    move v0, p0
    goto :merge

    :else
    move v0, p0

    :merge
    if-le p1, p2, :skip
    move p0, p1

    :skip
    mul-int/lit8 v0, v0, 0x64
    add-int/2addr v0, p0
    return v0
.end method

# 'p0' is never changed: phi and moves should be removed
.method public static notChanged(II)I
    .registers 4

    if-eqz p1, :else
    invoke-static {p0}, Lvariables/TestUselessPhiMergedVar;->use(I)V
    move v0, p0
    goto :merge

    :else
    move v0, p0

    :merge
    mul-int/lit8 v0, v0, 0x7
    return v0
.end method

.method public static use(I)V
    .registers 1
    return-void
.end method

.method public check()V
    .registers 5

    const/4 v0, 0x1
    const/4 v1, 0x2
    const/4 v2, 0x5
    invoke-static {v0, v1, v2}, Lvariables/TestUselessPhiMergedVar;->swapInLoop(III)I
    move-result v3
    const/16 v2, 0xc9 # 201
    invoke-static {v2, v3}, Lvariables/TestUselessPhiMergedVar;->assertEquals(II)V

    const/4 v2, 0x0
    invoke-static {v0, v1, v2}, Lvariables/TestUselessPhiMergedVar;->savedCopy(III)I
    move-result v3
    const/16 v2, 0x66 # 102
    invoke-static {v2, v3}, Lvariables/TestUselessPhiMergedVar;->assertEquals(II)V

    const/4 v2, 0x5
    invoke-static {v0, v1, v2}, Lvariables/TestUselessPhiMergedVar;->savedCopy(III)I
    move-result v3
    const/16 v2, 0x65 # 101
    invoke-static {v2, v3}, Lvariables/TestUselessPhiMergedVar;->assertEquals(II)V

    return-void
.end method

.method private static assertEquals(II)V
    .registers 4

    if-ne p0, p1, :fail
    return-void

    :fail
    new-instance v0, Ljava/lang/AssertionError;
    invoke-direct {v0, p1}, Ljava/lang/AssertionError;-><init>(I)V
    throw v0
.end method
