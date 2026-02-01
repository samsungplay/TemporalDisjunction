package com.infiniteplay.temporaldisjunction;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.*;
import java.nio.ByteBuffer;

public final class IOUtil {


    /**
     * overload using AudioFormat
     *
     * @param input  raw PCM data
     *               limit of file size for wave file: < 2^(2*4) - 36 bytes (~4GB)
     * @param output file to encode to in wav format
     * @param format corresponding audioformat for PCM data
     * @throws IOException in event of an error between input/output files
     * @see <a href="http://soundfile.sapp.org/doc/WaveFormat/">soundfile.sapp.org/doc/WaveFormat</a>
     */
    static public void PCMToWAV(File input, File output, AudioFormat format) throws IOException {
        int bitsPerSample;


        AudioFormat.Encoding formatEncoding = format.getEncoding();
        if (AudioFormat.Encoding.PCM_UNSIGNED.equals(formatEncoding)) {
            bitsPerSample = 8;
        } else if (AudioFormat.Encoding.PCM_FLOAT.equals(formatEncoding)) {
            bitsPerSample = 32;
        } else {
            bitsPerSample = 16;
        }

        PCMToWAV(input, output, format.getChannels(), (int) format.getSampleRate(), bitsPerSample);
    }

    /**
     * @param input         raw PCM data
     *                      limit of file size for wave file: < 2^(2*4) - 36 bytes (~4GB)
     * @param output        file to encode to in wav format
     * @param channelCount  number of channels: 1 for mono, 2 for stereo, etc.
     * @param sampleRate    sample rate of PCM audio
     * @param bitsPerSample bits per sample, i.e. 16 for PCM16
     * @throws IOException in event of an error between input/output files
     * @see <a href="http://soundfile.sapp.org/doc/WaveFormat/">soundfile.sapp.org/doc/WaveFormat</a>
     */
    static public void PCMToWAV(File input, File output, int channelCount, int sampleRate, int bitsPerSample) throws IOException {
        final int inputSize = (int) input.length();

        try (OutputStream encoded = new FileOutputStream(output)) {
            // WAVE RIFF header
            writeToOutput(encoded, "RIFF"); // chunk id
            writeToOutput(encoded, 36 + inputSize); // chunk size
            writeToOutput(encoded, "WAVE"); // format

            // SUB CHUNK 1 (FORMAT)
            writeToOutput(encoded, "fmt "); // subchunk 1 id
            writeToOutput(encoded, 16); // subchunk 1 size
            writeToOutput(encoded, (short) 1); // audio format (1 = PCM)
            writeToOutput(encoded, (short) channelCount); // number of channelCount
            writeToOutput(encoded, sampleRate); // sample rate
            writeToOutput(encoded, sampleRate * channelCount * bitsPerSample / 8); // byte rate
            writeToOutput(encoded, (short) (channelCount * bitsPerSample / 8)); // block align
            writeToOutput(encoded, (short) bitsPerSample); // bits per sample

            // SUB CHUNK 2 (AUDIO DATA)
            writeToOutput(encoded, "data"); // subchunk 2 id
            writeToOutput(encoded, inputSize); // subchunk 2 size
            copy(new FileInputStream(input), encoded);
        }
    }


    /**
     * Size of buffer used for transfer, by default
     */
    private static final int TRANSFER_BUFFER_SIZE = 10 * 1024;

    /**
     * Writes string in big endian form to an output stream
     *
     * @param output stream
     * @param data   string
     * @throws IOException
     */
    public static void writeToOutput(OutputStream output, String data) throws IOException {
        for (int i = 0; i < data.length(); i++)
            output.write(data.charAt(i));
    }

    public static void writeToOutput(OutputStream output, int data) throws IOException {
        output.write(data >> 0);
        output.write(data >> 8);
        output.write(data >> 16);
        output.write(data >> 24);
    }

    public static void writeToOutput(OutputStream output, short data) throws IOException {
        output.write(data >> 0);
        output.write(data >> 8);
    }

    public static long copy(InputStream source, OutputStream output)
            throws IOException {
        return copy(source, output, TRANSFER_BUFFER_SIZE);
    }

    public static long copy(InputStream source, OutputStream output, int bufferSize) throws IOException {
        long read = 0L;
        byte[] buffer = new byte[bufferSize];
        for (int n; (n = source.read(buffer)) != -1; read += n) {
            output.write(buffer, 0, n);
        }
        return read;
    }


    public static void rewindOggFile(InputStream inputStream, String out_path) throws IOException {
//
//        if(out_path.lastIndexOf(".") != -1)
//            out_path = out_path.substring(0,out_path.lastIndexOf("."));

        net.minecraft.client.sound.OggAudioStream audio = new net.minecraft.client.sound.OggAudioStream(inputStream);

//        //TemporalDisjunctionMod.LOGGER.info("sample rate : " + audio.getFormat().getSampleRate());
//        //TemporalDisjunctionMod.LOGGER.info("channels: " + audio.getFormat().getChannels());
//


        ByteBuffer buffer = audio.readAll();

        byte[] data = new byte[buffer.capacity()];

        buffer.limit(buffer.capacity());


        buffer.get(data);


        if (audio.getFormat().getChannels() == 1) {
            byte[] data_stereo_buffer = new byte[buffer.capacity() * 2];
//            //TemporalDisjunctionMod.LOGGER.info("Is mono .wav audio, converting stereo....");
            for (int i = 0; i < data.length; i += 2) {
                data_stereo_buffer[i * 2 + 0] = data[i];
                data_stereo_buffer[i * 2 + 1] = data[i + 1];
                data_stereo_buffer[i * 2 + 2] = data[i];
                data_stereo_buffer[i * 2 + 3] = data[i + 1];
            }

            data = data_stereo_buffer;
//            //TemporalDisjunctionMod.LOGGER.info("Done");

        }


        int shortsPerSample = 2;

        int sampleI = data.length - shortsPerSample;


        byte[] rewindAudioData = new byte[data.length];

        for (int i = 0; i < data.length; i += shortsPerSample) {
            System.arraycopy(data, i, rewindAudioData, sampleI, shortsPerSample);
            sampleI -= shortsPerSample;
        }


        FileOutputStream fos = new FileOutputStream(out_path + ".pcm");
        fos.write(rewindAudioData);
        fos.close();

        File pcmFile = new File(out_path + ".pcm");
        File wavFile = new File(out_path + ".wav");


        AudioFormat audioFormat = new AudioFormat(audio.getFormat().getEncoding(), audio.getFormat().getSampleRate(), audio.getFormat().getSampleSizeInBits(), 2, audio.getFormat().getFrameSize(), audio.getFormat().getFrameRate(), audio.getFormat().isBigEndian());

        PCMToWAV(pcmFile, wavFile, audioFormat);

        InputStream stream = null;
        try {
            stream = new FileInputStream(wavFile);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }

        InputStream bufferedInput = new BufferedInputStream(stream);
        AudioInputStream audioStream = null;
        try {
            audioStream = AudioSystem.getAudioInputStream(bufferedInput);
        } catch (UnsupportedAudioFileException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }

//        //TemporalDisjunctionMod.LOGGER.info(".wav channels: " + audioStream.getFormat().getChannels());


        VorbisEncoder.encode(new FileInputStream(out_path + ".wav"), new FileOutputStream(out_path + "_rewind.ogg"));

        pcmFile.delete();
        wavFile.delete();
    }

}