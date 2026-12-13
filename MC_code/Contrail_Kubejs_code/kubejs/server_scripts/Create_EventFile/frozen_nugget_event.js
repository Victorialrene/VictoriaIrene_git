ItemEvents.rightClicked('contrail:frozen_nugget', event => {
    event.player.addXP(15)
    event.player.mainHandItem.shrink(1)
})