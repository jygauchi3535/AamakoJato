package org.jyaguchi.jmi.voice;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

/** Shared compact conversation card. Last final recognition and outcome survive
 * background audio diagnostics; speaker status is based on actual engine events.
 * All methods are called on Swing's EDT. */
public final class VoiceFeedback extends JPanel {
    private final JLabel heardTitle=new JLabel(),replyTitle=new JLabel();
    private final JTextArea heard=new JTextArea(2,24),reply=new JTextArea(3,24);
    private final JLabel output=new JLabel(),action=new JLabel();
    private String lang="en";
    private boolean enabled,available;
    public VoiceFeedback(){
        super();setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        setAlignmentX(LEFT_ALIGNMENT);setBorder(new CompoundBorder(new LineBorder(new Color(145,178,176)),new EmptyBorder(6,8,6,8)));
        setBackground(new Color(232,246,244));setOpaque(true);
        heardTitle.setFont(heardTitle.getFont().deriveFont(Font.BOLD));replyTitle.setFont(replyTitle.getFont().deriveFont(Font.BOLD));
        heard.setName("jmi-conversation-heard");reply.setName("jmi-conversation-reply");output.setName("jmi-conversation-audio");action.setName("jmi-conversation-action");
        for(JTextArea a:new JTextArea[]{heard,reply}){a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);a.setOpaque(false);a.setAlignmentX(LEFT_ALIGNMENT);}
        for(JComponent c:new JComponent[]{heardTitle,heard,replyTitle,reply,output,action}){c.setAlignmentX(LEFT_ALIGNMENT);add(c);}
        reset("en",false);
    }
    private String pick(String en,String ja){return lang.equals("ja")?ja:en;}
    public void reset(String language,boolean speak){
        lang=language;enabled=speak;available=false;action.setText("");action.setVisible(false);
        heardTitle.setText(pick("YOU SAID · final recognition","認識した音声"));
        replyTitle.setText(pick("SYSTEM RESPONSE","システム応答"));
        heard.setText(pick("Waiting for a final phrase.","確定した音声を待っています。"));
        reply.setText(pick("No command result yet.","コマンド結果はまだありません。"));
        status(enabled?pick("Checking speaker…","スピーカー確認中…"):pick("Text only","テキスト応答のみ"));
    }
    public void action(String en,String ja){String s=pick(en,ja);action.setText(s);action.setToolTipText(s);action.setVisible(!s.isBlank());}
    private void status(String s){output.setText(s);output.setToolTipText(s);}
    public void recognized(String phrase,int score){heard.setText(phrase+"  ·  "+score+"%");heard.setCaretPosition(0);}
    public void pending(){reply.setForeground(new Color(41,71,83));reply.setText(pick("Checking the command…","コマンドを確認中…"));}
    public void response(String message,boolean accepted){
        reply.setForeground(accepted?new Color(12,93,77):new Color(130,56,27));
        reply.setText(message);reply.setCaretPosition(0);
        if(enabled&&available)status(pick("Reply ready; waiting for speaker","応答準備完了・音声出力待ち"));
    }
    public void correctedOutcome(String message){reply.setForeground(new Color(130,56,27));reply.setText(message);reply.setCaretPosition(0);}
    public boolean audioEvent(VoiceEngine.Event e){
        switch(e.kind()){
            case "ready" -> {available=enabled&&Boolean.parseBoolean(e.detail());status(!enabled?pick("Text only","テキスト応答のみ"):available?pick("Speaker ready","音声応答準備完了"):pick("Speaker unavailable · text only","音声出力不可・テキスト応答のみ"));return true;}
            case "speaking" -> {status(pick("Speaking · microphone paused","発話中・マイク一時停止"));return true;}
            case "spoken" -> {status(pick("Reply playback completed","音声再生完了"));return true;}
            case "ttsError" -> {available=false;status(pick("Speaker failed · text only","音声出力失敗・テキスト応答のみ"));return true;}
            case "listening" -> {return true;} // do not overwrite last playback outcome
            default -> {return false;}
        }
    }
    public void ended(){
        if(output.getText().equals(pick("Speaking · microphone paused","発話中・マイク一時停止")))status(pick("Playback interrupted","音声再生中断"));
        else status(pick("Capture stopped · last response retained","聞き取り停止・最後の応答を表示"));
    }
}
