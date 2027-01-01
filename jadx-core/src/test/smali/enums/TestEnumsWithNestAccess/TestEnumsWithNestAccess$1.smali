.class final enum Lenums/TestEnumsWithNestAccess$1;
.super Lenums/TestEnumsWithNestAccess;


# annotations
.annotation system Ldalvik/annotation/EnclosingClass;
    value = Lenums/TestEnumsWithNestAccess;
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x4010
    name = null
.end annotation


# direct methods
.method private constructor <init>(Ljava/lang/String;ILjava/lang/String;)V
    .registers 5

    const/4 v0, 0x0

    invoke-direct {p0, p1, p2, p3, v0}, Lenums/TestEnumsWithNestAccess;-><init>(Ljava/lang/String;ILjava/lang/String;Lenums/TestEnumsWithNestAccess-IA;)V

    sget-object p1, Ljava/lang/System;->out:Ljava/io/PrintStream;

    const-string p2, "init"

    invoke-virtual {p1, p2}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V

    return-void
.end method

.method synthetic constructor <init>(Ljava/lang/String;ILjava/lang/String;Lenums/TestEnumsWithNestAccess-IA;)V
    .registers 5

    invoke-direct {p0, p1, p2, p3}, Lenums/TestEnumsWithNestAccess$1;-><init>(Ljava/lang/String;ILjava/lang/String;)V

    return-void
.end method


# virtual methods
.method apply(I)I
    .registers 2

    add-int/lit8 p1, p1, 0x1

    return p1
.end method
