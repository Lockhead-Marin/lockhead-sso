# flows

Authentication flows, ACR levels and required actions (LH-005, then LH-015 and LH-028); see `../README.md` for the merge rules.

* `10-browser-lockhead.yaml`: realm attribute `acr.loa.map`, browser flow `browser-lockhead`, post-broker flow `lockhead-post-broker`, their authenticator configs and the enrolment required actions.
  The flow structure and why it is built this way are in the file header and in `lockhead/wiki/realm-design.md`.
* `20-amr-client-scope.yaml`: client scope `lockhead-amr` with the AMR mapper, made a default scope; LH-013 takes it over into `tokens/`.

The flows use the Lockhead providers `lockhead-condition-user-in-group`, `lockhead-condition-requested-acr` and `lockhead-require-acr` from `lockhead/authenticators`, so the server must include the Lockhead modules: the upstream image used by `dev/compose.yaml` refuses this file.
The automated check is `BrowserLockheadFlowTest` in `lockhead/tests`, which loads these files.
