/***********************************
 * @author: YuZhangWang
 * @date: 2021-09-28 22:37:00
 * @link: https://yuzhang.wang/
 ***********************************/

package wang.yuzhang;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

public class SplitFile
{
    private static final int BufferSize = 8192;

    public static void main(String[] Arguments)
    {
        if (Arguments.length < 2)
        {
            System.out.println("用法：java wang.yuzhang.SplitFile <split|merge> <文件路径> <分片数>");
            System.out.println("合并时第三参数可省略，例如：java wang.yuzhang.SplitFile merge src/a.txt_0");
            return;
        }

        try
        {
            if ("split".equalsIgnoreCase(Arguments[0]) && Arguments.length == 3)
            {
                SplitFile(Paths.get(Arguments[1]), Integer.parseInt(Arguments[2]));
            }
            else if ("merge".equalsIgnoreCase(Arguments[0]))
            {
                MergeFile(Paths.get(Arguments[1]));
            }
            else
            {
                throw new IllegalArgumentException("未知操作：" + Arguments[0]);
            }
        }
        catch (IOException | IllegalArgumentException ErrorObject)
        {
            System.err.println("文件处理失败：" + ErrorObject.getMessage());
        }
    }

    public static void SplitFile(Path SourcePath, int PartCount) throws IOException
    {
        if (PartCount < 1)
        {
            throw new IllegalArgumentException("分片数必须大于 0");
        }
        if (!Files.isRegularFile(SourcePath))
        {
            throw new IllegalArgumentException("源文件不存在或不是普通文件：" + SourcePath);
        }

        long FileSize = Files.size(SourcePath);
        if (FileSize < PartCount)
        {
            throw new IllegalArgumentException("文件太小，无法拆分成 " + PartCount + " 个非空分片");
        }

        long BasePartSize = FileSize / PartCount;
        long Remainder = FileSize % PartCount;
        try (InputStream SourceStream = new BufferedInputStream(Files.newInputStream(SourcePath)))
        {
            byte[] Buffer = new byte[BufferSize];
            for (int PartIndex = 0; PartIndex < PartCount; PartIndex++)
            {
                long PartSize = BasePartSize + (PartIndex < Remainder ? 1 : 0);
                Path PartPath = Paths.get(SourcePath.toString() + "_" + PartIndex);
                try (OutputStream PartStream = new BufferedOutputStream(Files.newOutputStream(
                         PartPath, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)))
                {
                    CopyExactly(SourceStream, PartStream, PartSize, Buffer);
                }
            }
        }
        System.out.println("拆分完成，共 " + PartCount + " 个分片。");
    }

    public static void MergeFile(Path PartPath) throws IOException
    {
        String PartText = PartPath.toString();
        int SeparatorIndex = PartText.lastIndexOf('_');
        if (SeparatorIndex < 0 || SeparatorIndex == PartText.length() - 1)
        {
            throw new IllegalArgumentException("分片文件名必须形如 source.txt_0");
        }

        String BasePathText = PartText.substring(0, SeparatorIndex);
        Integer.parseInt(PartText.substring(SeparatorIndex + 1));
        Path OutputPath = Paths.get(BasePathText + ".merged");
        int PartCount = 0;
        while (Files.isRegularFile(Paths.get(BasePathText + "_" + PartCount)))
        {
            PartCount++;
        }
        if (PartCount == 0)
        {
            throw new IllegalArgumentException("找不到任何连续分片");
        }

        byte[] Buffer = new byte[BufferSize];
        try (OutputStream OutputStreamValue = new BufferedOutputStream(
                 Files.newOutputStream(OutputPath, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)))
        {
            for (int PartIndex = 0; PartIndex < PartCount; PartIndex++)
            {
                Path InputPart = Paths.get(BasePathText + "_" + PartIndex);
                try (InputStream PartStream = new BufferedInputStream(Files.newInputStream(InputPart)))
                {
                    int ReadLength;
                    while ((ReadLength = PartStream.read(Buffer)) != -1)
                    {
                        OutputStreamValue.write(Buffer, 0, ReadLength);
                    }
                }
            }
        }
        System.out.println("合并完成：" + OutputPath.toAbsolutePath());
    }

    private static void CopyExactly(InputStream SourceStream, OutputStream TargetStream, long ByteCount, byte[] Buffer)
        throws IOException
    {
        long Remaining = ByteCount;
        while (Remaining > 0)
        {
            int RequestedSize = (int)Math.min(Buffer.length, Remaining);
            int ReadLength = SourceStream.read(Buffer, 0, RequestedSize);
            if (ReadLength < 0)
            {
                throw new IOException("源文件意外结束");
            }
            TargetStream.write(Buffer, 0, ReadLength);
            Remaining -= ReadLength;
        }
    }
}
