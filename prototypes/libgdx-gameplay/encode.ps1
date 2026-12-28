# Encodes raw I420 frames plus a WAV into an H.264/AAC MP4 with the installed VLC.
param(
    [Parameter(Mandatory)][string]$Frames,
    [Parameter(Mandatory)][string]$Audio,
    [Parameter(Mandatory)][string]$Output,
    [int]$Width = 1920, [int]$Height = 1080, [int]$Fps = 60, [int]$Crf = 18, [int]$TimeoutSeconds = 7200
)
$ErrorActionPreference = 'Stop'
$vlc = 'C:\Program Files\VideoLAN\VLC\vlc.exe'
if (-not (Test-Path $vlc)) { throw 'Hace falta VLC para codificar el vídeo.' }
$Frames = (Resolve-Path $Frames).Path
$audioUri = ([Uri](Resolve-Path $Audio).Path).AbsoluteUri
$Output = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Output)
if (Test-Path $Output) { Remove-Item $Output }

$sout = "#transcode{vcodec=h264,venc=x264{preset=medium,crf=$Crf,profile=high},fps=$Fps,acodec=mp4a,ab=192,channels=2,samplerate=48000}" +
        ":std{access=file,mux=mp4,dst='$Output'}"
$arguments = "-I dummy --dummy-quiet --no-one-instance --no-sout-smem-time-sync --demux rawvideo --rawvid-fps $Fps " +
        "--rawvid-width $Width --rawvid-height $Height --rawvid-chroma I420 `"$Frames`" " +
        "`":input-slave=$audioUri`" `":sout=$sout`" vlc://quit"
$process = Start-Process $vlc -ArgumentList $arguments -PassThru
if (-not $process.WaitForExit($TimeoutSeconds * 1000)) { $process.Kill(); throw 'VLC no ha terminado a tiempo.' }
if (-not (Test-Path $Output)) { throw 'VLC no ha generado el vídeo.' }
Get-Item $Output | Select-Object FullName, Length
