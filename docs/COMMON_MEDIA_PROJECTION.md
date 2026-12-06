# Common playback projection

YDouyin uses MediaEngineProjection and MediaTimelineProjection for a read-only playback diagnostic projection. It is fed by the already validated holder/player state and existing native progress reads; no extra polling, no work IDs, no transport authority and no new MediaSession. Identity/generation changes and process release clear old media samples, and only a fresh current sample is exported. Strict transport samples remain independently verified. This is real integration of common media projection, not a claim that Android system-media publication is enabled.
