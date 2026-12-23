package dev.tabstyle.common;

import java.security.PrivateKey;

/** The key pair that Mojang gives an account for signed chat, with Mojang's certificate for the public half. */
public final class ChatKeys {
    final PrivateKey privateKey;
    final byte[] publicKey;
    final byte[] certificate;
    final long expires;

    /** The public key in its standard (X.509) encoding, the time when the certificate ends in milliseconds. */
    public ChatKeys(PrivateKey privateKey, byte[] publicKey, byte[] certificate, long expires) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.certificate = certificate;
        this.expires = expires;
    }
}
