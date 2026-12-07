# 🎨 Background Generator · Material You

A lightweight, customizable web & Android background generator featuring an adaptive **Material You (Material Design 3)** interface. Create solid colors, multi-stop gradients, or blended custom image wallpapers and export them in any resolution.

🌐 **Live Demo:** https://v1nguard.github.io/gradient-background-generator/
[App Preview](preview.png)

## 📦 Download (Android & Offline Web)
Grab the ready-to-use builds from the **[Releases](https://github.com)** section:
* **Android App (`.apk`):** Install natively on your Android device.
* **Standalone Web (`.html`):** Download a single HTML file and open it in any browser to use completely offline.

## ✨ Features

* **4 Background Types:**
  * Solid color
  * Linear gradient (with custom angle control from 0° to 360°)
  * Radial gradient
  * Conic gradient
* **Multi-Color Palettes:** Add, edit, and manage multiple color stops to build smooth transitions.
* **Custom Dimensions:** Set any output width and height (e.g., `1920 × 1080` for desktop or custom sizes for mobile and social media).
* **Blur Effect:** Adjustable Gaussian blur (`px`) for soft, frosted-glass style wallpapers.
* **Custom Image Overlay:** Upload your own image, adjust its opacity (`0–100%`), and choose between *Cover*, *Contain*, or *Stretch* fit modes.
* **Dynamic Material You Theme:**
  * Pick any custom seed color (e.g., `#6750A4`) to automatically generate a full tonal palette (*Primary, Secondary, Tertiary, Surface, Error*).
  * Switch between **Light**, **Dark**, and **System** appearance modes.
* **Instant Export:** Download the final result as a high-resolution **PNG** file in one click.

## 🛠 Tech Stack
* **Web Core:** HTML5, CSS3, Vanilla JavaScript
* **Rendering:** HTML5 Canvas API
* **Design System:** Dynamic Material You (Material Design 3) color theming
* **Mobile Wrapper:** Native Android WebView (`Java` / `Gradle`)

## 🚀 Getting Started (Local Web)

No build tools, dependencies, or API keys required.

1. Clone the repository:
   ```bash
   git clone https://github.com
   cd gradient-background-generator
   ```

2. Open `index.html` directly in any modern web browser.

## 🤖 Development Note
Created via **vibe-coding** with the help of an AI assistant.

## 📄 License
MIT
