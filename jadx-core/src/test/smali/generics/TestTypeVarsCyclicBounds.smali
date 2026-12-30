.class public Lgenerics/TestTypeVarsCyclicBounds;
.super Ljava/lang/Object;

.annotation system Ldalvik/annotation/Signature;
    value = {
        "<A:TB;B:TA;>",
        "Ljava/lang/Object;"
    }
.end annotation

.method public test(Ljava/lang/Object;)Ljava/lang/Object;
    .registers 2

    .annotation system Ldalvik/annotation/Signature;
        value = {
            "(TA;)TB;"
        }
    .end annotation

    const/4 p1, 0x0

    return-object p1
.end method
