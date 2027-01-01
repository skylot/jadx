.class public enum Lenums/TestEnumsWithNestAccess;
.super Ljava/lang/Enum;


# annotations
.annotation system Ldalvik/annotation/Signature;
    value = {
        "Ljava/lang/Enum<",
        "Lenums/TestEnumsWithNestAccess;",
        ">;"
    }
.end annotation


# static fields
.field private static final synthetic $VALUES:[Lenums/TestEnumsWithNestAccess;

.field public static final enum NONE:Lenums/TestEnumsWithNestAccess;

.field public static final enum PLUS:Lenums/TestEnumsWithNestAccess;


# instance fields
.field private final sign:Ljava/lang/String;


# direct methods
.method private static synthetic $values()[Lenums/TestEnumsWithNestAccess;
    .registers 2

    sget-object v0, Lenums/TestEnumsWithNestAccess;->PLUS:Lenums/TestEnumsWithNestAccess;

    sget-object v1, Lenums/TestEnumsWithNestAccess;->NONE:Lenums/TestEnumsWithNestAccess;

    filled-new-array {v0, v1}, [Lenums/TestEnumsWithNestAccess;

    move-result-object v0

    return-object v0
.end method

.method static constructor <clinit>()V
    .registers 5

    new-instance v0, Lenums/TestEnumsWithNestAccess$1;

    const-string v1, "+"

    const/4 v2, 0x0

    const-string v3, "PLUS"

    const/4 v4, 0x0

    invoke-direct {v0, v3, v4, v1, v2}, Lenums/TestEnumsWithNestAccess$1;-><init>(Ljava/lang/String;ILjava/lang/String;Lenums/TestEnumsWithNestAccess-IA;)V

    sput-object v0, Lenums/TestEnumsWithNestAccess;->PLUS:Lenums/TestEnumsWithNestAccess;

    new-instance v0, Lenums/TestEnumsWithNestAccess;

    const/4 v1, 0x1

    const-string v2, "0"

    const-string v3, "NONE"

    invoke-direct {v0, v3, v1, v2}, Lenums/TestEnumsWithNestAccess;-><init>(Ljava/lang/String;ILjava/lang/String;)V

    sput-object v0, Lenums/TestEnumsWithNestAccess;->NONE:Lenums/TestEnumsWithNestAccess;

    invoke-static {}, Lenums/TestEnumsWithNestAccess;->$values()[Lenums/TestEnumsWithNestAccess;

    move-result-object v0

    sput-object v0, Lenums/TestEnumsWithNestAccess;->$VALUES:[Lenums/TestEnumsWithNestAccess;

    return-void
.end method

.method private constructor <init>(Ljava/lang/String;ILjava/lang/String;)V
    .registers 4
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "(",
            "Ljava/lang/String;",
            ")V"
        }
    .end annotation

    invoke-direct {p0, p1, p2}, Ljava/lang/Enum;-><init>(Ljava/lang/String;I)V

    iput-object p3, p0, Lenums/TestEnumsWithNestAccess;->sign:Ljava/lang/String;

    return-void
.end method

.method synthetic constructor <init>(Ljava/lang/String;ILjava/lang/String;Lenums/TestEnumsWithNestAccess-IA;)V
    .registers 5

    invoke-direct {p0, p1, p2, p3}, Lenums/TestEnumsWithNestAccess;-><init>(Ljava/lang/String;ILjava/lang/String;)V

    return-void
.end method

.method public static valueOf(Ljava/lang/String;)Lenums/TestEnumsWithNestAccess;
    .registers 2

    const-class v0, Lenums/TestEnumsWithNestAccess;

    invoke-static {v0, p0}, Ljava/lang/Enum;->valueOf(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;

    move-result-object p0

    check-cast p0, Lenums/TestEnumsWithNestAccess;

    return-object p0
.end method

.method public static values()[Lenums/TestEnumsWithNestAccess;
    .registers 1

    sget-object v0, Lenums/TestEnumsWithNestAccess;->$VALUES:[Lenums/TestEnumsWithNestAccess;

    invoke-virtual {v0}, [Lenums/TestEnumsWithNestAccess;->clone()Ljava/lang/Object;

    move-result-object v0

    check-cast v0, [Lenums/TestEnumsWithNestAccess;

    return-object v0
.end method


# virtual methods
.method apply(I)I
    .registers 2

    return p1
.end method
