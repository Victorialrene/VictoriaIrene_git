ItemEvents.rightClicked('contrail:experience_ingot', event => {
    event.player.addXP(75)
    event.player.mainHandItem.shrink(1)
})