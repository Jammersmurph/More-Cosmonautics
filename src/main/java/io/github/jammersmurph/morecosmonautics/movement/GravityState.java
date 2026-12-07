package io.github.jammersmurph.morecosmonautics.movement;

/**
 * Server-authoritative artificial gravity, synchronized through vanilla entity data.
 * Never write this state on the client or store it in a static player/world cache.
 */
public interface GravityState {
    java.util.UUID morecosmonautics$gravityShip();

    void morecosmonautics$setGravityShip(java.util.UUID ship);

    boolean morecosmonautics$hasArtificialGravity();

    void morecosmonautics$setArtificialGravity(boolean active);

    org.joml.Quaternionf morecosmonautics$gravityFrame();

    void morecosmonautics$setGravityFrame(org.joml.Quaternionf frame);

    boolean morecosmonautics$shipGravityEnabled();

    void morecosmonautics$setShipGravityEnabled(boolean enabled);

    boolean morecosmonautics$gravityPosePending();
}
