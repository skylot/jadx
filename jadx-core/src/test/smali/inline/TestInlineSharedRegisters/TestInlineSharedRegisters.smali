.class public Linline/TestInlineSharedRegisters;
.super Ljava/lang/Object;

.field public static final SAME:Ljava/lang/Object;

.method public static list()[Linline/TestInlineSharedRegisters$Item;
    .registers 13

    const/4 v7, 0x2

    const/4 v8, 0x0

    const/4 v9, 0x1

    new-array v0, v7, [Linline/TestInlineSharedRegisters$Item;

    new-instance v1, Linline/TestInlineSharedRegisters$Item;

    const-string v2, "a"

    new-array v3, v7, [Ljava/lang/Object;

    sget-object v4, Linline/TestInlineSharedRegisters;->SAME:Ljava/lang/Object;

    aput-object v4, v3, v8

    new-instance v4, Linline/TestInlineSharedRegisters$Check;

    invoke-direct {v4, v8}, Linline/TestInlineSharedRegisters$Check;-><init>(I)V

    aput-object v4, v3, v9

    invoke-direct {v1, v2, v3}, Linline/TestInlineSharedRegisters$Item;-><init>(Ljava/lang/String;[Ljava/lang/Object;)V

    aput-object v1, v0, v8

    new-instance v10, Linline/TestInlineSharedRegisters$Item;

    const-string v2, "b"

    new-array v12, v7, [Ljava/lang/Object;

    sget-object v4, Linline/TestInlineSharedRegisters;->SAME:Ljava/lang/Object;

    aput-object v4, v12, v8

    new-instance v4, Linline/TestInlineSharedRegisters$Check;

    invoke-direct {v4, v9}, Linline/TestInlineSharedRegisters$Check;-><init>(I)V

    aput-object v4, v12, v9

    invoke-direct {v10, v2, v12}, Linline/TestInlineSharedRegisters$Item;-><init>(Ljava/lang/String;[Ljava/lang/Object;)V

    aput-object v10, v0, v9

    return-object v0
.end method
