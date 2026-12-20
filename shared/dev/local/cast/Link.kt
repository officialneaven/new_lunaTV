package dev.local.cast

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.webrtc.*

/** One directional video, no audio capture, STUN service or cloud relay. All ownership is on main. */
class Link(ctx: Context, private val end: () -> Unit) : PeerConnection.Observer {
    private val handler = Handler(Looper.getMainLooper())
    val egl = EglBase.create()
    val factory: PeerConnectionFactory
    var sink: VideoSink? = null
    private var closed = false
    private var connected = false
    private var gathered: ((String) -> Unit)? = null
    private var remoteVideo: VideoTrack? = null
    private val pc: PeerConnection
    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx.applicationContext)
            .setEnableInternalTracer(false).createInitializationOptions())
        factory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .createPeerConnectionFactory()
        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
        }
        pc = checkNotNull(factory.createPeerConnection(config, this))
        handler.postDelayed({ if (!closed && !connected) end() }, 24000)
    }

    private fun main(block: () -> Unit) { handler.post { if (!closed) block() } }
    private fun observer(done: () -> Unit = {}): SdpObserver = object : SdpObserver {
        override fun onSetSuccess() = main(done)
        override fun onCreateSuccess(desc: SessionDescription) = main {
            pc.setLocalDescription(observer(), desc)
        }
        override fun onCreateFailure(message: String) = main(end)
        override fun onSetFailure(message: String) = main(end)
    }
    fun send(video: VideoTrack, ready: (String) -> Unit) {
        gathered = ready
        pc.addTrack(video, listOf("web"))
        pc.createOffer(observer(), MediaConstraints())
    }
    fun accept(answer: String) {
        if (!closed) pc.setRemoteDescription(observer(), SessionDescription(SessionDescription.Type.ANSWER, answer))
    }

    /** Read just the encoder's quality restriction. Stats never leave this device. */
    fun senderPressure(result: (String?) -> Unit) {
        if (closed) return
        if (!connected) { result(null); return }
        pc.getStats { report ->
            val reason = report.statsMap.values.firstOrNull {
                it.type == "outbound-rtp" && it.members["kind"] == "video"
            }?.members?.get("qualityLimitationReason") as? String
            main { result(reason) }
        }
    }
    fun receive(offer: String, ready: (String) -> Unit) {
        gathered = ready
        pc.setRemoteDescription(observer { pc.createAnswer(observer(), MediaConstraints()) },
            SessionDescription(SessionDescription.Type.OFFER, offer))
    }
    override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {
        if (state == PeerConnection.IceGatheringState.COMPLETE) main {
            gathered?.invoke(pc.localDescription.description)
            gathered = null
        }
    }
    override fun onTrack(transceiver: RtpTransceiver) {
        val track = transceiver.receiver.track() as? VideoTrack ?: return
        main { remoteVideo = track; sink?.let { track.addSink(it) } }
    }
    override fun onConnectionChange(state: PeerConnection.PeerConnectionState) = main {
        when (state) {
            PeerConnection.PeerConnectionState.CONNECTED -> connected = true
            PeerConnection.PeerConnectionState.DISCONNECTED, PeerConnection.PeerConnectionState.FAILED,
            PeerConnection.PeerConnectionState.CLOSED -> end()
            else -> Unit
        }
    }
    fun close() {
        if (closed) return
        closed = true
        handler.removeCallbacksAndMessages(null)
        sink?.let { remoteVideo?.removeSink(it) }
        pc.dispose()
        factory.dispose()
        egl.release()
    }
    override fun onSignalingChange(state: PeerConnection.SignalingState) {}
    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {}
    override fun onIceConnectionReceivingChange(on: Boolean) {}
    override fun onIceCandidate(c: IceCandidate) {}
    override fun onIceCandidatesRemoved(c: Array<out IceCandidate>) {}
    override fun onAddStream(stream: MediaStream) {}
    override fun onRemoveStream(stream: MediaStream) {}
    override fun onDataChannel(channel: DataChannel) {}
    override fun onRenegotiationNeeded() {}
}
