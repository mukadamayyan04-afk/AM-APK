package ai.openraphael.security

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts provider credentials using a non-exportable Android Keystore AES-GCM key. */
class ProviderKeyStore(context:Context) {
 private val prefs=context.getSharedPreferences("raphael_provider_secrets",Context.MODE_PRIVATE)
 private val alias="openraphael.provider.keys.v1"
 private fun key():SecretKey {
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (ks.getKey(alias,null) as? SecretKey)?.let{return it}
  val gen=KeyGenerator.getInstance("AES","AndroidKeyStore")
  gen.init(android.security.keystore.KeyGenParameterSpec.Builder(alias,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 @Synchronized fun put(provider:String,secret:String) {
  require(provider in setOf("gemini","openai","openrouter") && secret.isNotBlank() && secret.length<=4096)
  val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key())
  val value=Base64.encodeToString(c.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(secret.toByteArray()),Base64.NO_WRAP)
  check(prefs.edit().putString(provider,value).commit())
 }
 @Synchronized fun get(provider:String):String? {
  require(provider in setOf("gemini","openai","openrouter"))
  val value=prefs.getString(provider,null)?:return null
  return runCatching { val p=value.split(":",limit=2); require(p.size==2); val c=Cipher.getInstance("AES/GCM/NoPadding")
   c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)))
   c.doFinal(Base64.decode(p[1],Base64.NO_WRAP)).toString(Charsets.UTF_8)
  }.getOrNull()
 }
 fun has(provider:String):Boolean = !get(provider).isNullOrBlank()\n fun remove(provider:String){require(provider in setOf("gemini","openai","openrouter"));prefs.edit().remove(provider).apply()}
}
