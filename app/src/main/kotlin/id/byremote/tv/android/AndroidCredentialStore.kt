package id.byremote.tv.android

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import id.byremote.tv.controller.CredentialStore
import id.byremote.tv.driver.atv.ClientIdentity
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Date
import javax.security.auth.x500.X500Principal

/**
 * Identitas klien TLS per TV di Android Keystore (kunci RSA 2048 non-exportable, sertifikat self-signed dibuat Keystore).
 * Apakah JSSE/Conscrypt dapat memakai kunci Keystore untuk client auth ke TV nyata = [Belum diverifikasi] (Q-16, S-01).
 * TODO(Q-16): bila ternyata tidak bisa, siapkan kunci perangkat lunak terenkripsi dengan kunci Keystore (ADR 0005).
 */
class AndroidCredentialStore : CredentialStore {
    private val keyStore: KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun alias(tvId: Long) = "$ALIAS_PREFIX$tvId"

    /** @throws java.security.GeneralSecurityException bila Keystore bermasalah; pemanggil memetakannya ke kegagalan koneksi. */
    @Synchronized
    fun identityFor(tvId: Long): ClientIdentity {
        val alias = alias(tvId)
        if (!keyStore.containsAlias(alias)) generate(alias)
        val key = keyStore.getKey(alias, null) as? PrivateKey ?: throw java.security.KeyStoreException("kunci hilang: $alias")
        val cert = keyStore.getCertificate(alias) as? X509Certificate ?: throw java.security.KeyStoreException("sertifikat hilang: $alias")
        return ClientIdentity(key, cert)
    }

    private fun generate(alias: String) {
        val now = System.currentTimeMillis()
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setKeySize(KEY_BITS)
            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
            .setCertificateSubject(X500Principal("CN=Byremote TV"))
            .setCertificateNotBefore(Date(now - CLOCK_SKEW_MS))
            .setCertificateNotAfter(Date(now + VALIDITY_MS))
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, PROVIDER).apply { initialize(spec) }.generateKeyPair()
    }

    @Synchronized
    override fun deleteAll(tvId: Long) {
        if (keyStore.containsAlias(alias(tvId))) keyStore.deleteEntry(alias(tvId))
    }

    @Synchronized
    override fun hasAny(tvId: Long): Boolean = keyStore.containsAlias(alias(tvId))

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS_PREFIX = "byremote-client-"
        const val KEY_BITS = 2048
        const val CLOCK_SKEW_MS = 24L * 60 * 60 * 1000
        const val VALIDITY_MS = 20L * 365 * 24 * 60 * 60 * 1000
    }
}
