package org.jyaguchi.jmi.remote;

import org.jyaguchi.jmi.remote.RemoteProtocol.Response;

/** A remote client never invents application execution. Speak the service-owned
 * response if supplied; otherwise use the actual protocol outcome. */
public final class RemoteVoiceReply {
    private RemoteVoiceReply(){}
    public static String from(Response response,String lang){
        if(response.reply()!=null&&!response.reply().isBlank())return response.reply();
        if(response.accepted())return msg(lang,"The service accepted your command.","サービスがコマンドを受け付けました。");
        return switch(response.code()){
            case "LOW_CONFIDENCE"->msg(lang,"The service rejected the confidence score. Please repeat the command.","信頼度が不足しています。もう一度話してください。");
            case "UNKNOWN_COMMAND"->msg(lang,"The service did not recognize that command.","サービスでコマンドを認識できませんでした。");
            case "UNCERTAIN"->uncertain(lang);
            case "DECLINED"->msg(lang,"The service declined the command. Check its current state.","コマンドが拒否されました。現在の状態を確認してください。");
            default->msg(lang,"The service rejected the request. Please check the session.","リクエストが拒否されました。セッションを確認してください。");
        };
    }
    public static String uncertain(String lang){return msg(lang,"I could not confirm the command result. Please check the host state before trying again.","実行結果を確認できませんでした。再試行する前にホストの状態を確認してください。");}
    public static String test(String lang){return msg(lang,"I recognized your voice. This is a test; no command was sent.","音声を認識しました。テストのためコマンドは送信していません。");}
    public static String unmatched(String lang){return msg(lang,"I could not confirm that phrase. Please repeat a command from the guide.","コマンドを確認できませんでした。案内にある語句をもう一度話してください。");}
    private static String msg(String lang,String en,String ja){return "ja".equals(lang)?ja:en;}
}
