ItemEvents.rightClicked('contrail:experience_mass', event => {
    event.player.addXP(675)
    event.player.mainHandItem.shrink(1)
})