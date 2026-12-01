# Approved voice-first home

The user selected the Android home concept for both app and website. Supersedes the landscape hero in the original HORIZON.md. No landscape imagery.

Android: retain current activity/service and all callbacks. Replace presentation only: #081921 background, #8CF1D7 accent, central radial-gradient microphone orb and waveform, home/work/recent shortcuts, fuel/parking, real TMAP/Bluetooth/mic state. Voice button must call existing voice start/stop logic; waveform only reacts to actual recognition state, no fake listening. Use 48dp minimum touch targets, accessibility labels, reduced motion and scroll for small screens. Do not change destination confirmation, permissions, or release gates.

Remote currently lacks the newer device-tested local code. Integrate after pushing that source to a separate branch. Build and test on the device before merging. Web public/index.html is a static product introduction, not a microphone or navigation implementation. Do not replace current production site without comparing its latest source and release status.
