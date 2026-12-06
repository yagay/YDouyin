# Common playback and recovery

Pin YCommon 0.1.21. Shared native invocation tracker preserves existing GuardedHook diagnostics. PlaybackStateCore commits only observed native isPlaying=true, retains paused generation for the same engine/video, and rejects changed owners. Resume ticket carries confirmed generation and uses RecoveryCommandReservation for command ownership; lifecycle CallbackEpoch rejects stale delayed work. Actual audio-focus listeners are not added: existing Android mode, music-active, lockscreen and player checks stay unchanged. No device confirmation claimed.
