-- TEST-ONLY (D4-39 CW-2, GB-IR-02). A NON-TRANSACTIONAL migration used ONLY by the Proof 1 CW-2 probe's scratch
-- database to show that the single-connection candidate refuses it before anything is applied (its effect and its
-- history row could not share one commit). Never configured for any other database; never on the production classpath.
CREATE INDEX CONCURRENTLY gateb_cw2_nontx_idx ON gateb_p1e_step3 (id);
