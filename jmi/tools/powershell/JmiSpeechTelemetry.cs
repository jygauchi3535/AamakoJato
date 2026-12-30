// Windows PowerShell 5.1 / .NET Framework System.Speech.
// Native managed callbacks avoid cross-thread PowerShell script-block callbacks.
using System;
using System.Diagnostics;
using System.Globalization;
using System.Speech.Recognition;
using System.Threading;

namespace Jyaguchi.Jmi.Voice {
    public sealed class SpeechTelemetry : IDisposable {
        private readonly SpeechRecognitionEngine engine;
        private readonly object sync = new object();
        private readonly AutoResetEvent completed = new AutoResetEvent(false);
        private readonly Stopwatch clock = Stopwatch.StartNew();
        private long lastLevel, lastPartial;
        private bool active, disposed, timedOut;
        private RecognitionResult result;
        private Exception error;
        public bool SpeechSeen { get; private set; }
        public bool RejectedSeen { get; private set; }
        public SpeechTelemetry(SpeechRecognitionEngine engine) {
            if (engine == null) throw new ArgumentNullException("engine");
            this.engine = engine;
            engine.AudioLevelUpdated += Level;
            engine.SpeechDetected += Detected;
            engine.SpeechHypothesized += Hypothesis;
            engine.SpeechRecognitionRejected += Rejected;
            engine.SpeechRecognized += Recognized;
            engine.AudioSignalProblemOccurred += Problem;
            engine.RecognizeCompleted += Completed;
        }
        private static string Clean(string text) {
            if (String.IsNullOrWhiteSpace(text)) return "-";
            text = text.Replace('\r', ' ').Replace('\n', ' ').Trim();
            return text.Length > 240 ? text.Substring(0, 240) : text;
        }
        private static int Score(RecognitionResult r) {
            return r == null ? 0 : Math.Max(0, Math.Min(100, (int)Math.Floor(100*r.Confidence)));
        }
        private static void Line(string line) { Console.WriteLine(line); Console.Out.Flush(); }
        private void Level(object sender, AudioLevelUpdatedEventArgs e) {
            lock (sync) {
                if (!active) return;
                long now = clock.ElapsedMilliseconds;
                if (now-lastLevel < 100) return;
                lastLevel = now;
                Line("LEVEL " + Math.Max(0, Math.Min(100,e.AudioLevel)).ToString(CultureInfo.InvariantCulture));
            }
        }
        private void Detected(object sender, SpeechDetectedEventArgs e) {
            lock (sync) { if (active && !SpeechSeen) { SpeechSeen = true; Line("SPEECH"); } }
        }
        private void Hypothesis(object sender, SpeechHypothesizedEventArgs e) {
            lock (sync) {
                if (!active) return;
                SpeechSeen = true;
                long now = clock.ElapsedMilliseconds;
                if (now-lastPartial < 150) return;
                lastPartial = now;
                Line("PARTIAL " + Score(e.Result).ToString(CultureInfo.InvariantCulture) + " " + Clean(e.Result == null ? null : e.Result.Text));
            }
        }
        private void Rejected(object sender, SpeechRecognitionRejectedEventArgs e) {
            lock (sync) {
                if (!active) return;
                SpeechSeen = true; RejectedSeen = true;
                Line("REJECTED " + Score(e.Result).ToString(CultureInfo.InvariantCulture) + " " + Clean(e.Result == null ? null : e.Result.Text));
            }
        }
        private void Recognized(object sender, SpeechRecognizedEventArgs e) {
            lock (sync) { if (active) { SpeechSeen = true; result = e.Result; } }
        }
        private void Problem(object sender, AudioSignalProblemOccurredEventArgs e) {
            lock (sync) { if (active) Line("AUDIO_PROBLEM " + e.AudioSignalProblem.ToString()); }
        }
        private void Completed(object sender, RecognizeCompletedEventArgs e) {
            lock (sync) {
                if (disposed) return;
                if (e.Error != null) error = e.Error;
                if (e.Cancelled) result = null;
                active = false;
                completed.Set();
            }
        }
        public RecognitionResult RecognizeOnce() {
            if (disposed) throw new ObjectDisposedException("SpeechTelemetry");
            lock (sync) {
                completed.Reset(); active = true; result = null; error = null;
                SpeechSeen = false; RejectedSeen = false; lastLevel = -1000; lastPartial = -1000; timedOut = false;
            }
            try {
                engine.RecognizeAsync(RecognizeMode.Single);
                if (!completed.WaitOne(30000)) {
                    lock(sync) { timedOut = true; active = false; result = null; }
                    engine.RecognizeAsyncCancel();
                    if (!completed.WaitOne(3000)) throw new TimeoutException("Speech recognition did not stop; restart voice control.");
                }
                lock(sync) {
                    active = false;
                    if (error != null) throw new InvalidOperationException("Speech recognition failed", error);
                    return timedOut ? null : result;  // Only the final SpeechRecognized event can supply a command.
                }
            } finally { lock(sync) { active = false; } }
        }
        public void Dispose() {
            lock(sync) { if (disposed) return; disposed = true; active = false; }
            engine.AudioLevelUpdated -= Level;
            engine.SpeechDetected -= Detected;
            engine.SpeechHypothesized -= Hypothesis;
            engine.SpeechRecognitionRejected -= Rejected;
            engine.SpeechRecognized -= Recognized;
            engine.AudioSignalProblemOccurred -= Problem;
            engine.RecognizeCompleted -= Completed;
            completed.Dispose();
        }
    }
}
