.class public final Lconditions/TestLostReturnInIf;
.super Ljava/lang/Object;

.field private first:I
.field private last:I

.method public isEmpty()Z
    .registers 3
    iget v0, p0, Lconditions/TestLostReturnInIf;->first:I
    iget v1, p0, Lconditions/TestLostReturnInIf;->last:I
    if-le v0, v1, :not_empty
    const/4 v0, 0x1
    return v0
    :not_empty
    const/4 v0, 0x0
    return v0
.end method

.method public equals(Ljava/lang/Object;)Z
    .registers 4

    instance-of v0, p1, Lconditions/TestLostReturnInIf;
    if-eqz v0, :false

    invoke-virtual {p0}, Lconditions/TestLostReturnInIf;->isEmpty()Z
    move-result v0
    if-eqz v0, :compare

    move-object v0, p1
    check-cast v0, Lconditions/TestLostReturnInIf;
    invoke-virtual {v0}, Lconditions/TestLostReturnInIf;->isEmpty()Z
    move-result v0
    if-nez v0, :true

    :compare
    iget v0, p0, Lconditions/TestLostReturnInIf;->first:I
    check-cast p1, Lconditions/TestLostReturnInIf;
    iget v1, p1, Lconditions/TestLostReturnInIf;->first:I
    if-ne v0, v1, :false

    iget v0, p0, Lconditions/TestLostReturnInIf;->last:I
    iget p1, p1, Lconditions/TestLostReturnInIf;->last:I
    if-ne v0, p1, :false

    :true
    const/4 p1, 0x1
    goto :return

    :false
    const/4 p1, 0x0

    :return
    return p1
.end method
