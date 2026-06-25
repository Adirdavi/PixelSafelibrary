# 🛡️ PixelSafeLibrary - Android Steganography & Cryptography Library

![Platform](https://img.shields.io/badge/Platform-Android-brightgreen.svg)
![Language](https://img.shields.io/badge/Language-Kotlin-blue.svg)
![Encryption](https://img.shields.io/badge/Encryption-AES--256--CBC-orange.svg)
![Architecture](https://img.shields.io/badge/Architecture-LSB_Steganography-purple.svg)

An advanced, lightweight Android library that allows developers to securely encrypt text payloads using **AES-256-CBC** and hide them invisibly within image pixels using **LSB (Least Significant Bit) Steganography**.

Includes a built-in interactive custom Canvas view (`EntropyCompareView`) to visually inspect and compare the original and encoded images with an "Entropy Heatmap".
---
## Video For Example


https://github.com/user-attachments/assets/e4eaaaf7-6268-43a1-8f0f-0dff5a61262f


---

## 🏗️ Architecture Flow

```mermaid
graph TD
    A[Secret Message] --> B[AES-256 Encryption]
    P[User Password] -->|SHA-256| B
    B --> C[Encrypted Payload + Magic Header]
    
    I[Cover Image Bitmap] --> D[LSB Encoder]
    C --> D
    
    D --> E[Encoded Stego Image]
    E -->|Visually Identical| F[Gallery / Share]
```

---

## ✨ Key Features

1. **`SteganoEngine`**: The core cryptography and bit-manipulation engine.
   - **Double-Layer Security**: Encrypts the payload with dynamic IV blocks before hiding it.
   - **LSB Encoding/Decoding**: Distributes data bits seamlessly across the lowest bits of the Red, Green, and Blue pixel channels.
   - **Smart Capacity Calculation**: Automatically calculates the maximum bytes that can fit in an image (`(width * height * 3) / 8` bytes).
   
2. **`EntropyCompareView` (Custom UI View)**:
   - **Split Compare Slider**: Slide horizontally to preview the original (left) and encoded (right) images seamlessly.
   - **Entropy Heatmap**: Highlights the modified LSB bits in glowing Neon Cyan (`#00E5FF`) on a dark background to show the exact steganographic distribution.

## 🛠️ How to Integrate

### 1. Add JitPack Repository
Add it in your root `settings.gradle.kts` at the end of repositories:
```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

### 2. Add Gradle Dependency
Add the dependency to your app module's `build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.github.Adirdavi:PixelSafelibrary:1.0.0")
}
```

### 2. Include Custom Views in XML Layouts

```xml
<com.classy.pixelsafelibrary.views.EntropyCompareView
    android:id="@+id/entropyCompareView"
    android:layout_width="match_parent"
    android:layout_height="300dp"
    android:background="#0B1329" />
```

### 3. Hide Secret Messages (Encode)

```kotlin
import com.classy.pixelsafelibrary.SteganoEngine

try {
    // 1. Encrypt message with a password
    val encryptedPayload = SteganoEngine.encrypt("My Secret Message", "Password123")
    
    // 2. Hide within the image pixels
    val encodedBitmap = SteganoEngine.encode(coverBitmap, encryptedPayload)
    
    // 3. Set to view slider for comparison
    entropyCompareView.setBitmaps(coverBitmap, encodedBitmap)
    
} catch (e: Exception) {
    e.printStackTrace()
}
```

### 4. Extract Secret Messages (Decode)

```kotlin
import com.classy.pixelsafelibrary.SteganoEngine

try {
    // 1. Extract hidden payload from image
    val payload = SteganoEngine.decode(encodedBitmap)
    
    if (payload != null) {
        // 2. Decrypt the payload using the password
        val decryptedMessage = SteganoEngine.decrypt(payload, "Password123")
        println("Decrypted secret: $decryptedMessage")
    } else {
        println("No secret message found in this image.")
    }
} catch (e: javax.crypto.BadPaddingException) {
    println("Incorrect password or corrupt image payload.")
}
```



## 🛡️ Under the Hood

- **Encryption Algorithm**: `AES/CBC/PKCS5Padding`
- **Key Derivation**: `SHA-256` digest of the user's password.
- **Data Integrity**: Uses a `SHLD` 4-byte magic header to verify the presence of PixelSafeLibrary data before attempting extraction, avoiding random noise decoding.
