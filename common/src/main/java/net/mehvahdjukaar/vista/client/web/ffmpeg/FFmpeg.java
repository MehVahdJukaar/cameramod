package net.mehvahdjukaar.vista.client.web.ffmpeg;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

//our ffmpeg instance
public final class FFmpeg {

    private final Path ffprobePath;
    private final Path ffmpegPath;

    public FFmpeg(Path ffmpegPath, Path ffprobePath) {
        this.ffmpegPath = ffmpegPath;
        this.ffprobePath = ffprobePath;
    }

    public Process runFFmpeg(String... args) throws IOException {
        return run(ffmpegPath, args);
    }

    public Process runFFprobe(String... args) throws IOException {
        return run(ffprobePath, args);
    }

    public Process decode(String input, List<String> outputArgs) throws IOException {
        List<String> args = new ArrayList<>(List.of("-hide_banner", "-loglevel", "error"));
        args.addAll(inputArgs(input));
        args.addAll(outputArgs);
        return runFFmpeg(args.toArray(String[]::new));
    }

    public Process encode(int width, int height, int fps, String output) throws IOException {
        return runFFmpeg("-hide_banner", "-loglevel", "error", "-y",
                "-f", "rawvideo", "-pix_fmt", "rgb0", "-s", width + "x" + height, "-r", "" + fps, "-i", "-",
                "-pix_fmt", "yuv420p", output);
    }

    public Process addAudio(String video, String pcm, int sampleRate, String output) throws IOException {
        return runFFmpeg("-hide_banner", "-loglevel", "error", "-y", "-i", video,
                "-f", "s16le", "-ar", "" + sampleRate, "-ac", "1", "-i", pcm,
                "-c:v", "copy", "-c:a", "aac", output);
    }

    public static List<String> inputArgs(String input) {
        if (input.startsWith("http://") || input.startsWith("https://")) {
            return List.of("-user_agent", "Mozilla/5.0", "-reconnect", "1", "-reconnect_streamed", "1", "-i", input);
        }
        return List.of("-i", input);
    }

    private Process run(Path bin, String... args) throws IOException {
        String[] cmd = new String[args.length + 1];
        cmd[0] = bin.toString();
        System.arraycopy(args, 0, cmd, 1, args.length);
        return new ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
    }

}
