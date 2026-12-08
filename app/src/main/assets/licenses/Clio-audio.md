# Clio audio effects

VoicePlus-cn 1.33, modified 2026-12-08. SPDX-License-Identifier: GPL-3.0-only.
Credit goes to the Clio Audiobook Player contributors (mryx007/clio-audiobook-player) and its upstream Voice by Paul Woitaschek and contributors. VoicePlus credits remain in the repository README. The complete GPLv3 text is in LICENSE.md in the accompanying source.

Reference commit: https://github.com/mryx007/clio-audiobook-player/tree/2b4edb0f826d054c7b5b4e4661973b7c45aab669

The preset table comes from EqualizerSetting.kt. The peaking filters use the Q of 1.2 from EqualizerAudioProcessor.kt. The output stage uses the 30000 PCM16 knee and asymmetric tanh headroom from GainAudioProcessor.kt. VolumeGain.kt, OnlyAudioRenderersFactory.kt, EqualizerDialog.kt and EqualizerAudioProcessorTest.kt informed integration and verification.

VoicePlus-cn combines filtering and gain in one floating-point stage, compensates positive EQ with preamp headroom, skips bands at or above Nyquist, and crossfades parameter changes over 15 ms. The settings UI, scope selection, local persistence and tests are specific to this fork.
