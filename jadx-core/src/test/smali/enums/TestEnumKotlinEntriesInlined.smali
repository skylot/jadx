.class public final enum Lenums/TestEnumKotlinEntriesInlined;
.super Ljava/lang/Enum;

# static fields
.field public static final enum a:Lenums/TestEnumKotlinEntriesInlined;
.field public static final enum b:Lenums/TestEnumKotlinEntriesInlined;
.field public static final enum c:Lenums/TestEnumKotlinEntriesInlined;
.field public static final enum d:Lenums/TestEnumKotlinEntriesInlined;
.field private static final synthetic e:[Lenums/TestEnumKotlinEntriesInlined;

# direct methods
.method static constructor <clinit>()V
    .registers 6

    new-instance v0, Lenums/TestEnumKotlinEntriesInlined;
    const-string v1, "REPLACE"
    const/4 v2, 0x0
    invoke-direct {v0, v1, v2}, Lenums/TestEnumKotlinEntriesInlined;-><init>(Ljava/lang/String;I)V
    sput-object v0, Lenums/TestEnumKotlinEntriesInlined;->a:Lenums/TestEnumKotlinEntriesInlined;

    new-instance v1, Lenums/TestEnumKotlinEntriesInlined;
    const-string v2, "KEEP"
    const/4 v3, 0x1
    invoke-direct {v1, v2, v3}, Lenums/TestEnumKotlinEntriesInlined;-><init>(Ljava/lang/String;I)V
    sput-object v1, Lenums/TestEnumKotlinEntriesInlined;->b:Lenums/TestEnumKotlinEntriesInlined;

    new-instance v2, Lenums/TestEnumKotlinEntriesInlined;
    const-string v3, "APPEND"
    const/4 v4, 0x2
    invoke-direct {v2, v3, v4}, Lenums/TestEnumKotlinEntriesInlined;-><init>(Ljava/lang/String;I)V
    sput-object v2, Lenums/TestEnumKotlinEntriesInlined;->c:Lenums/TestEnumKotlinEntriesInlined;

    new-instance v3, Lenums/TestEnumKotlinEntriesInlined;
    const-string v4, "APPEND_OR_REPLACE"
    const/4 v5, 0x3
    invoke-direct {v3, v4, v5}, Lenums/TestEnumKotlinEntriesInlined;-><init>(Ljava/lang/String;I)V
    sput-object v3, Lenums/TestEnumKotlinEntriesInlined;->d:Lenums/TestEnumKotlinEntriesInlined;

    const/4 v4, 0x4
    new-array v4, v4, [Lenums/TestEnumKotlinEntriesInlined;
    const/4 v5, 0x0
    aput-object v0, v4, v5
    const/4 v5, 0x1
    aput-object v1, v4, v5
    const/4 v5, 0x2
    aput-object v2, v4, v5
    const/4 v5, 0x3
    aput-object v3, v4, v5
    sput-object v4, Lenums/TestEnumKotlinEntriesInlined;->e:[Lenums/TestEnumKotlinEntriesInlined;

    invoke-static {v4}, Lfgnu;->a([Ljava/lang/Enum;)Ljava/lang/Object;
    return-void
.end method

.method private constructor <init>(Ljava/lang/String;I)V
    .registers 3
    invoke-direct {p0, p1, p2}, Ljava/lang/Enum;-><init>(Ljava/lang/String;I)V
    return-void
.end method

.method public static values()[Lenums/TestEnumKotlinEntriesInlined;
    .registers 1
    sget-object v0, Lenums/TestEnumKotlinEntriesInlined;->e:[Lenums/TestEnumKotlinEntriesInlined;
    invoke-virtual {v0}, Ljava/lang/Object;->clone()Ljava/lang/Object;
    move-result-object v0
    check-cast v0, [Lenums/TestEnumKotlinEntriesInlined;
    return-object v0
.end method
