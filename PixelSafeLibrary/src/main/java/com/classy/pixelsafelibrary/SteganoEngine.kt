package com.classy.pixelsafelibrary

import android.graphics.Bitmap
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object SteganoEngine {

    private const val MAGIC_HEADER = "SHLD"
    private const val HEADER_SIZE = 8 // 4 bytes for magic, 4 bytes for size

    /**
     * Derives a 256-bit AES key from a user password using SHA-256.
     */
    private fun getAESKey(password: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Encrypts a message string using AES-256-CBC.
     * Prepend a random 16-byte IV to the returned byte array.
     */
    fun encrypt(message: String, password: String): ByteArray {
        val key = getAESKey(password)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        
        val iv = ByteArray(16)
        SecureRandom().nextBytes(iv)
        val ivSpec = IvParameterSpec(iv)
        
        cipher.init(Cipher.ENCRYPT_MODE, key, ivSpec)
        val encryptedPayload = cipher.doFinal(message.toByteArray(Charsets.UTF_8))
        
        return iv + encryptedPayload
    }

    /**
     * Decrypts an AES-256-CBC payload containing a 16-byte prepended IV.
     */
    fun decrypt(encryptedBytes: ByteArray, password: String): String {
        if (encryptedBytes.size <= 16) {
            throw IllegalArgumentException("נתוני קלט קצרים מדי לפענוח.")
        }
        val key = getAESKey(password)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        
        val iv = ByteArray(16)
        System.arraycopy(encryptedBytes, 0, iv, 0, 16)
        val ivSpec = IvParameterSpec(iv)
        
        val ciphertext = ByteArray(encryptedBytes.size - 16)
        System.arraycopy(encryptedBytes, 16, ciphertext, 0, ciphertext.size)
        
        cipher.init(Cipher.DECRYPT_MODE, key, ivSpec)
        val decryptedBytes = cipher.doFinal(ciphertext)
        
        return String(decryptedBytes, Charsets.UTF_8)
    }

    /**
     * Calculates the maximum capacity in bytes of secret payload that can be stored in the image.
     */
    fun getMaxPayloadCapacity(width: Int, height: Int): Int {
        val totalBits = width * height * 3
        val totalBytes = totalBits / 8
        return if (totalBytes > HEADER_SIZE) totalBytes - HEADER_SIZE else 0
    }

    /**
     * Encodes a payload byte array into a bitmap's Red, Green, and Blue LSB channels.
     * @return a new mutable Bitmap containing the hidden data.
     */
    fun encode(coverBitmap: Bitmap, payload: ByteArray): Bitmap {
        val width = coverBitmap.width
        val height = coverBitmap.height
        val maxCapacity = getMaxPayloadCapacity(width, height)
        
        if (payload.size > maxCapacity) {
            throw IllegalArgumentException("ההודעה המוצפנת גדולה מדי עבור התמונה הזו. קיבולת מקסימלית: $maxCapacity בתים.")
        }

        // Build 8-byte header: Magic (4 bytes) + Payload length (4 bytes)
        val magicBytes = MAGIC_HEADER.toByteArray(Charsets.UTF_8)
        val len = payload.size
        val header = ByteArray(HEADER_SIZE)
        System.arraycopy(magicBytes, 0, header, 0, 4)
        header[4] = (len shr 24).toByte()
        header[5] = (len shr 16).toByte()
        header[6] = (len shr 8).toByte()
        header[7] = len.toByte()

        val fullData = header + payload
        val totalBits = fullData.size * 8
        
        val outputBitmap = coverBitmap.copy(Bitmap.Config.ARGB_8888, true)
        
        var bitIndex = 0
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (bitIndex >= totalBits) {
                    return outputBitmap
                }
                
                val pixelColor = outputBitmap.getPixel(x, y)
                val alpha = (pixelColor shr 24) and 0xFF
                var red = (pixelColor shr 16) and 0xFF
                var green = (pixelColor shr 8) and 0xFF
                var blue = pixelColor and 0xFF
                
                // Red LSB
                if (bitIndex < totalBits) {
                    val bytePos = bitIndex / 8
                    val bitPos = 7 - (bitIndex % 8)
                    val bit = (fullData[bytePos].toInt() shr bitPos) and 1
                    red = (red and 0xFE) or bit
                    bitIndex++
                }
                // Green LSB
                if (bitIndex < totalBits) {
                    val bytePos = bitIndex / 8
                    val bitPos = 7 - (bitIndex % 8)
                    val bit = (fullData[bytePos].toInt() shr bitPos) and 1
                    green = (green and 0xFE) or bit
                    bitIndex++
                }
                // Blue LSB
                if (bitIndex < totalBits) {
                    val bytePos = bitIndex / 8
                    val bitPos = 7 - (bitIndex % 8)
                    val bit = (fullData[bytePos].toInt() shr bitPos) and 1
                    blue = (blue and 0xFE) or bit
                    bitIndex++
                }
                
                val newColor = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
                outputBitmap.setPixel(x, y, newColor)
            }
        }
        
        return outputBitmap
    }

    /**
     * Decodes hidden bytes from a bitmap containing LSB steganography.
     * @return the extracted encrypted payload byte array, or null if no magic header is found.
     */
    fun decode(encodedBitmap: Bitmap): ByteArray? {
        val width = encodedBitmap.width
        val height = encodedBitmap.height
        
        val headerBits = HEADER_SIZE * 8
        val headerBytes = ByteArray(HEADER_SIZE)
        
        var bitIndex = 0
        var bytePos = 0
        var currentByte = 0
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (bitIndex >= headerBits) break
                
                val pixelColor = encodedBitmap.getPixel(x, y)
                val redLSB = (pixelColor shr 16) and 1
                val greenLSB = (pixelColor shr 8) and 1
                val blueLSB = pixelColor and 1
                
                val channels = listOf(redLSB, greenLSB, blueLSB)
                for (bit in channels) {
                    if (bitIndex < headerBits) {
                        val bitPos = 7 - (bitIndex % 8)
                        currentByte = currentByte or (bit shl bitPos)
                        bitIndex++
                        
                        if (bitIndex % 8 == 0) {
                            headerBytes[bytePos] = currentByte.toByte()
                            bytePos++
                            currentByte = 0
                        }
                    }
                }
            }
            if (bitIndex >= headerBits) break
        }
        
        // Verify Magic header
        val magicStr = String(headerBytes, 0, 4, Charsets.UTF_8)
        if (magicStr != MAGIC_HEADER) {
            return null // Not encoded by SteganoShield
        }
        
        // Parse Length
        val len = ((headerBytes[4].toInt() and 0xFF) shl 24) or
                  ((headerBytes[5].toInt() and 0xFF) shl 16) or
                  ((headerBytes[6].toInt() and 0xFF) shl 8) or
                  (headerBytes[7].toInt() and 0xFF)
                  
        if (len <= 0 || len > getMaxPayloadCapacity(width, height)) {
            return null
        }
        
        val totalBits = (HEADER_SIZE + len) * 8
        val fullBytes = ByteArray(HEADER_SIZE + len)
        
        bitIndex = 0
        bytePos = 0
        currentByte = 0
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (bitIndex >= totalBits) break
                
                val pixelColor = encodedBitmap.getPixel(x, y)
                val redLSB = (pixelColor shr 16) and 1
                val greenLSB = (pixelColor shr 8) and 1
                val blueLSB = pixelColor and 1
                
                val channels = listOf(redLSB, greenLSB, blueLSB)
                for (bit in channels) {
                    if (bitIndex < totalBits) {
                        val bitPos = 7 - (bitIndex % 8)
                        currentByte = currentByte or (bit shl bitPos)
                        bitIndex++
                        
                        if (bitIndex % 8 == 0) {
                            fullBytes[bytePos] = currentByte.toByte()
                            bytePos++
                            currentByte = 0
                        }
                    }
                }
            }
            if (bitIndex >= totalBits) break
        }
        
        val payload = ByteArray(len)
        System.arraycopy(fullBytes, HEADER_SIZE, payload, 0, len)
        return payload
    }
}
