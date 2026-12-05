param([string]$CmdFile,[string]$Dir)
$ErrorActionPreference='SilentlyContinue'
[Console]::OutputEncoding=[System.Text.Encoding]::UTF8
try{Add-Type -AssemblyName System.Runtime.WindowsRuntime}catch{}
if(-not ([System.Management.Automation.PSTypeName]'System.WindowsRuntimeSystemExtensions').Type){[void][System.Reflection.Assembly]::LoadFile('C:\Windows\Microsoft.NET\Framework64\v4.0.30319\System.Runtime.WindowsRuntime.dll')}
$null=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$null=[Windows.Storage.Streams.IRandomAccessStreamReference,Windows.Storage.Streams,ContentType=WindowsRuntime]
$asTask=([System.WindowsRuntimeSystemExtensions].GetMethods()|Where-Object{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0]
function Await($op,$type){$t=$asTask.MakeGenericMethod($type).Invoke($null,@($op));$t.Wait(5000)|Out-Null;$t.Result}
$mgr=Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$lastKey='';$artPath='';$artTries=0;$n=0
function Emit($s){[Console]::Out.WriteLine($s);[Console]::Out.Flush()}
while($true){
  $cur=$null
  foreach($s in $mgr.GetSessions()){ if($s.GetPlaybackInfo().PlaybackStatus -eq 'Playing'){$cur=$s;break} }
  if(-not $cur){$cur=$mgr.GetCurrentSession()}
  if(Test-Path $CmdFile){
    $c=(Get-Content $CmdFile -Raw).Trim(); Remove-Item $CmdFile -Force
    if($cur){ switch($c){
      'PLAY_PAUSE'{$null=$cur.TryTogglePlayPauseAsync()}
      'NEXT'{$null=$cur.TrySkipNextAsync()}
      'PREVIOUS'{$null=$cur.TrySkipPreviousAsync()} } }
  }
  if(-not $cur){ Emit '{"none":true}'; Start-Sleep -Milliseconds 700; continue }
  $p=Await ($cur.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
  $tl=$cur.GetTimelineProperties()
  $playing=($cur.GetPlaybackInfo().PlaybackStatus -eq 'Playing')
  $key=$cur.SourceAppUserModelId+'|'+$p.Title+'|'+$p.Artist
  if($key -ne $lastKey){$lastKey=$key;$artPath='';$artTries=0}
  if($artPath -eq '' -and $artTries -lt 8 -and $p.Thumbnail){
    $artTries++
    try{
      $rs=Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
      $st=[System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($rs)
      $n++; $f=Join-Path $Dir "art_$n.bin"
      $fs=[System.IO.File]::Create($f); $st.CopyTo($fs); $fs.Close(); $st.Close()
      if((Get-Item $f).Length -gt 0){$artPath=$f}else{Remove-Item $f}
    }catch{}
  }
  $pos=$tl.Position.TotalMilliseconds
  $dur=$tl.EndTime.TotalMilliseconds-$tl.StartTime.TotalMilliseconds
  if($playing){$pos+=([DateTimeOffset]::Now-$tl.LastUpdatedTime).TotalMilliseconds}
  if($dur -gt 0 -and $pos -gt $dur){$pos=$dur}
  if($pos -lt 0){$pos=0}
  $o=[pscustomobject]@{app=[string]$cur.SourceAppUserModelId;title=[string]$p.Title;artist=[string]$p.Artist;album=[string]$p.AlbumTitle;playing=$playing;pos=[long]$pos;dur=[long]$dur;art=$artPath}
  Emit ($o|ConvertTo-Json -Compress)
  Start-Sleep -Milliseconds 500
}
