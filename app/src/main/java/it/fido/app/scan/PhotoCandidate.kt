package it.fido.app.scan

/**
 * Il codice da proporre per una foto: un solo fotogramma, con le stesse regole della fotocamera
 * ([ScanProposal]). Il fotogramma viene offerto due volte, così i formati che chiedono due letture
 * uguali vengono accettati: la foto non cambia tra una lettura e l'altra. Kotlin puro.
 */
fun photoCandidate(frame: ScanFrame): ScanCandidate? {
    val proposal = ScanProposal(requiredFrames = 1)
    return proposal.offer(frame) ?: proposal.offer(frame)
}
