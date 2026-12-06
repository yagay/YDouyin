# Common settings transactions and search toolbar

YCommon 0.1.15 owns the search toolbar and transaction token, immutable batch capture, pending merge and duplicate completion rejection. YDouyin retains its existing busy rejection and SettingsStore validation/remote write policy. It uses the shared token to bind saving state to the accepted transaction. Search now uses the common back, input, clear and optional panel close controls. Host data and keys remain unchanged.
