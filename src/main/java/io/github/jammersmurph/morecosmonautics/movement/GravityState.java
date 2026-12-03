package io.github.jammersmurph.morecosmonautics.movement;

/**
 * Server-authoritative artificial gravity, synchronized through vanilla entity data.
 * Never write this state on the client or store it in a static player/world cache.
 */
public interface GravityState {
    boolean morecosmonautics$hasArtificialGravity();

    void morecosmonautics$setArtificialGravity(boolean active);

}
