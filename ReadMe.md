# Android Automated Packer (APK Shell Protection & Hardening Tool)

This project is an automated APK packing and hardening tool (v2.3) based on Java and Batch scripting. The core mechanism encrypts secondary DEX files (`classes2.dex`, `classes3.dex`, etc.), appends them to the end of the shell DEX (`classes.dex`), fixes the DEX headers, and repacks/resigns the APK to prevent static reverse engineering.

---

## 🛠️ How It Works & Architecture

```mermaid
graph TD
    A[Original APK Input] --> B[Step 3: Extract classes*.dex]
    B --> C[classes.dex Shell]
    B --> D[classes2/3/4.dex Payload]
    D --> E[Step 4: Compress into payload.zip]
    E --> F[Step 5: AES-128 Encryption]
    C --> G[Merge & Append to Tail]
    F --> G
    G --> H[Fix DEX Header]
    H --> I[Step 6: Overwrite DEX into APK]
    I --> J[Step 7: Sign APK with apksigner]
    J --> K[Output _secured.apk]
```

### 1. File Separation
* **`classes.dex`**: Acts as the "Shell Entry" loaded first by the Android system. It handles runtime decryption and dynamic loading of the actual payload code.
* **`classes2.dex`, `classes3.dex`, etc.**: The actual application code to be protected.

### 2. Encryption and Merging (`PackerMainV2.java`)
* Compresses secondary DEX files into `payload.zip`.
* Encrypts the zip file using **AES/ECB/PKCS5Padding** (default key: `MySecretKey12345`).
* Appends the encrypted payload zip directly onto the end of the shell `classes.dex`, followed by a 4-byte footer representing the size of the encrypted payload.

### 3. Fixing DEX Headers
To prevent the Android runtime from rejecting the modified `classes.dex`, the tool recalculates and updates the following header fields:
* **`file_size` (offset 32)**: Updated to the total merged file size.
* **`signature` (SHA-1, offset 12)**: Recalculated SHA-1 hash starting from offset 32 to the end of the file.
* **`checksum` (Adler32, offset 8)**: Recalculated Adler32 checksum starting from offset 12 to the end of the file.

---

## 📁 Directory Structure

```text
apk_packer/
├── bin/                       # Compiled Java class output
├── build-tools/               # Toolchain
│   ├── 7-Zip/                 # 7-Zip for APK modification
│   └── 33.0.1/                # Android Build Tools (apksigner)
├── input/                     # Put your original APK here
├── keystore/                  # JKS keystore files (default: dolphinviewer.jks)
├── output/                    # Hardened & signed APK output
├── src/
│   └── PackerMainV2.java      # Encryption and DEX merging logic
├── temp/                      # Intermediate temporary working directory
└── one-click-pack.bat         # Automated one-click packaging batch script
```

---

## 🚀 Execution Guide

### Option 1: One-Click Automated Packaging (Recommended)

This method automates the entire compilation, dex extraction, encryption, assembly, repackaging, and signing process.

#### Step 1: Install Prerequisites
Ensure you have the Java JDK installed, and the command `javac` is accessible from your console.

#### Step 2: Prepare the Keystore (Manual Copy)
To sign your APK, you need a signature keystore:
1. **Copy** your signature keystore file (e.g., `my_keystore.jks` or `dolphinviewer.jks`) and **paste** it into the `keystore/` folder.
2. Open `one-click-pack.bat` in a text editor and update the configurations with your keystore path, alias, and passwords:
   ```bat
   set "KEYSTORE_PATH=%BASE_DIR%keystore\your_keystore.jks"
   set "KEY_ALIAS=your_alias"
   set "STORE_PASS=your_password"
   set "KEY_PASS=your_password"
   ```

#### Step 3: Put your Target APK (Manual Copy)
1. **Copy** the original APK file that you want to pack/protect.
2. **Paste** it into the `input/` folder.
   > [!WARNING]
   > Make sure the `input/` folder contains **only one** APK file at a time.

#### Step 4: Run the Batch Script
Simply double-click `one-click-pack.bat` or run it via the terminal:
```cmd
.\one-click-pack.bat
```
The script will clean temporary files, compile Java, extract DEX components, encrypt secondary DEX files, rebuild the final APK, and automatically sign it.

#### Step 5: Get the Output APK (Result Location)
1. Navigate to the `output/` folder.
2. You will find the processed, hardened, and signed APK named `[OriginalName]_secured.apk` (e.g., `app-debug_secured.apk`).
3. This is the final product ready to be installed on your Android device.

---

### Option 2: Manual Step-by-Step Command Line Execution

If you wish to compile and run the Java core manually:

#### 1. Compile the Java Source
Compile the Java source file and place the output in the `bin/` directory:
```bash
javac -encoding UTF-8 -d bin src/PackerMainV2.java
```

#### 2. Run the Compiler Core
> [!IMPORTANT]
> Since `PackerMainV2.java` belongs to the package `src`, you **MUST** specify the fully qualified class name `src.PackerMainV2` when running it. Failing to do so will result in a `ClassNotFoundException`.

```bash
# Correct way to run:
java -cp bin src.PackerMainV2
```

*(Make sure that `temp/classes.dex` and `temp/payload.zip` exist before running this command manually).*

---

## 💡 Advanced Security Enhancements (For Experts)

To further elevate security against reverse engineers:

1. **Dynamic Key Extraction**
   * *Problem*: The AES key is hardcoded in the Java compiler. JADX/JEB can easily extract it.
   * *Mitigation*: Generate a randomized AES key/IV per compilation and embed it dynamically inside the DEX string pool, or reconstruct it at runtime using JNI/NDK (C/C++).
2. **In-Memory DEX Loading**
   * *Problem*: Writing decrypted DEX files to disk allows attackers to easily dump them.
   * *Mitigation*: Use `InMemoryDexClassLoader` on Android 8.0+ to load the decrypted payload byte array directly from memory without saving it to the filesystem.
3. **Anti-Debugging & Integrity Checks**
   * Inject anti-debugging checks (`android.os.Debug.isDebuggerConnected()`) and sign block integrity checks inside the shell DEX before loading the payload.