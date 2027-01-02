.class public final Ldeobf/a;
.super Ljava/lang/Object;
.source "SourceFile"

# direct methods
.method public foo(I)V
    .registers 2

    return-void
.end method

# synthetic bridge for: fun foo(x: Int = 42)
# non-void return keeps the RETURN instruction, and the invoke is not a
# tail call, so the [INVOKE] -> [RETURN] block structure is preserved
.method public static synthetic foo$default(Ldeobf/a;IILjava/lang/Object;)I
    .registers 5

    and-int/lit8 v0, p2, 0x1
    if-eqz v0, :cond_skip
    const/16 p1, 42

    :cond_skip
    invoke-virtual {p0, p1}, Ldeobf/a;->foo(I)V
    return p1
.end method

# synthetic bridge without return: exit block is unreachable,
# so it has no immediate dominator
.method public static synthetic bar$default(Ldeobf/a;IILjava/lang/Object;)V
    .registers 4

    :cond_loop
    goto :cond_loop
.end method
