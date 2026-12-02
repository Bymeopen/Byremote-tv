package id.byremote.tv.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import id.byremote.tv.controller.CredentialStore
import id.byremote.tv.driver.atv.ClientIdentity
import id.byremote.tv.driver.atv.SoftwareIdentity
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Identitas klien TLS per TV. IDENTITAS BARU berupa kunci RSA 2048 perangkat lunak + sertifikat self-signed, disimpan terenkripsi
 * AES-256-GCM dengan kunci pembungkus di Android Keystore (ADR 0013). Alasan: uji nyata (Xiaomi 17 dan POCO F4 GT ke TV Polytron
 * Android 14) menunjukkan tanda tangan RSA memakai kunci Keystore gagal di jabat tangan TLS (galat BoringSSL kelompok RSA);
 * klien Remote v2 lain yang berfungsi memakai kunci biasa. Identitas lama di Keystore (alias per TV) tetap dipakai bila ada.
 */
class AndroidCredentialStore(private val context: Context) : CredentialStore {
    private val keyStore: KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
    private val dir: File get() = File(context.noBackupFilesDir, "identities").apply { mkdirs() }
    private fun file(tvId: Long) = File(dir, "tv-$tvId.bin")

    private fun wrapKey(): SecretKey {
        (keyStore.getKey(WRAP_ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(WRAP_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
    }

    private fun saveSoftware(tvId: Long, identity: ClientIdentity) {
        val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, wrapKey()) }
        val sealed = cipher.iv + cipher.doFinal(SoftwareIdentity.encode(identity))
        val tmp = File(dir, "tv-$tvId.tmp")
        tmp.writeBytes(sealed)
        if (!tmp.renameTo(file(tvId))) { tmp.delete(); throw java.security.KeyStoreException("identitas tidak dapat disimpan") }
    }

    private fun loadSoftware(tvId: Long): ClientIdentity? {
        val f = file(tvId)
        if (!f.exists()) return null
        return try {
            val bytes = f.readBytes()
            val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.DECRYPT_MODE, wrapKey(), GCMParameterSpec(128, bytes, 0, IV_BYTES)) }
            SoftwareIdentity.decode(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
        } catch (e: javax.crypto.AEADBadTagException) {
            f.delete(); null // data rusak: buat ulang (TV harus dipasangkan ulang). Kegagalan Keystore sementara dilempar agar identitas tidak terhapus.
        } catch (e: IllegalArgumentException) {
            f.delete(); null
        } catch (e: java.io.IOException) {
            f.delete(); null // berkas terpotong/rusak: buat ulang
        }
    }

    private fun secretFile(tvId: Long, name: String = "secret") = File(dir, "$name-$tvId.bin")

    /** Rahasia sesi merek lain (token Samsung, client-key LG): AES-GCM dengan kunci pembungkus Keystore, di folder tanpa cadangan. */
    @Synchronized
    fun saveSecret(tvId: Long, value: String, name: String = "secret") {
        val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, wrapKey()) }
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val tmp = File(dir, "$name-$tvId.tmp")
        tmp.writeBytes(sealed)
        if (!tmp.renameTo(secretFile(tvId, name))) { tmp.delete(); throw java.security.KeyStoreException("rahasia tidak dapat disimpan") }
    }

    @Synchronized
    fun loadSecret(tvId: Long, name: String = "secret"): String? {
        val f = secretFile(tvId, name)
        if (!f.exists()) return null
        return try {
            val bytes = f.readBytes()
            val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.DECRYPT_MODE, wrapKey(), GCMParameterSpec(128, bytes, 0, IV_BYTES)) }
            String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
        } catch (e: javax.crypto.AEADBadTagException) { f.delete(); null
        } catch (e: IllegalArgumentException) { f.delete(); null
        } catch (e: java.io.IOException) { null } // galat IO sementara: berkas dibiarkan (jangan hapus rahasia dan pin yang sehat)
    }

    private fun alias(tvId: Long) = "$ALIAS_PREFIX$tvId"

    /** @throws java.security.GeneralSecurityException bila Keystore bermasalah; pemanggil memetakannya ke kegagalan koneksi. */
    @Synchronized
    fun identityFor(tvId: Long): ClientIdentity {
        loadSoftware(tvId)?.let { return it }
        val alias = alias(tvId)
        if (!keyStore.containsAlias(alias)) return SoftwareIdentity.generate().also { saveSoftware(tvId, it) }
        val key = keyStore.getKey(alias, null) as? PrivateKey ?: throw java.security.KeyStoreException("kunci hilang: $alias")
        val cert = keyStore.getCertificate(alias) as? X509Certificate ?: throw java.security.KeyStoreException("sertifikat hilang: $alias")
        return ClientIdentity(key, cert)
    }

    @Synchronized
    override fun deleteAll(tvId: Long) {
        file(tvId).delete()
        secretFile(tvId).delete(); secretFile(tvId, "pin").delete()
        if (keyStore.containsAlias(alias(tvId))) keyStore.deleteEntry(alias(tvId))
    }

    @Synchronized
    override fun hasAny(tvId: Long): Boolean = file(tvId).exists() || keyStore.containsAlias(alias(tvId))

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS_PREFIX = "byremote-client-"
        const val WRAP_ALIAS = "byremote-identity-wrap"
        const val AES_GCM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
