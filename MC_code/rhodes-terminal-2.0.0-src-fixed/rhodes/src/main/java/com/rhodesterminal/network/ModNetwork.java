package com.rhodesterminal.network;

import com.rhodesterminal.network.Packets.*;
import com.rhodesterminal.server.ServerHandlers;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 注册所有网络包。
 * 客户端处理器写成 lambda：lambda 体只有在客户端真正收到包时才执行，
 * 所以专用服务端永远不会加载 client 包里的类。
 */
public final class ModNetwork {
    private ModNetwork() {}

    /** 协议版本：改了包格式就 +1，版本不同的客户端会被拒绝连接并提示。 */
    public static final String VERSION = "2";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar(VERSION);

        // ---- C2S：都在服务端主线程上处理
        r.playToServer(Hello.TYPE, Hello.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.hello(p, ctx)));
        r.playToServer(SetProfile.TYPE, SetProfile.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.setProfile(p, ctx)));
        r.playToServer(UploadChunk.TYPE, UploadChunk.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.uploadChunk(p, ctx)));
        r.playToServer(CreatePost.TYPE, CreatePost.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.createPost(p, ctx)));
        r.playToServer(AddComment.TYPE, AddComment.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.addComment(p, ctx)));
        r.playToServer(ToggleLike.TYPE, ToggleLike.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.toggleLike(p, ctx)));
        r.playToServer(DeletePost.TYPE, DeletePost.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.deletePost(p, ctx)));
        r.playToServer(DeleteComment.TYPE, DeleteComment.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.deleteComment(p, ctx)));
        r.playToServer(OpenPost.TYPE, OpenPost.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.openPost(p, ctx)));
        r.playToServer(ImageRequest.TYPE, ImageRequest.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ServerHandlers.imageRequest(p, ctx)));

        // ---- S2C：在客户端主线程上处理
        r.playToClient(Profile.TYPE, Profile.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onProfile(p)));
        r.playToClient(Feed.TYPE, Feed.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onFeed(p)));
        r.playToClient(PostUpdate.TYPE, PostUpdate.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onPostUpdate(p)));
        r.playToClient(PostDetail.TYPE, PostDetail.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onPostDetail(p)));
        r.playToClient(UploadResult.TYPE, UploadResult.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onUploadResult(p)));
        r.playToClient(ImageChunk.TYPE, ImageChunk.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onImageChunk(p)));
        r.playToClient(Notice.TYPE, Notice.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.rhodesterminal.client.ClientPayloadHandler.onNotice(p)));
    }
}
