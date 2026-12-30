@echo off
chcp 65001 >nul
echo Procurando o Quest na rede... (deixe o launcher aberto nele)
powershell -NoProfile -Command "$u=New-Object Net.Sockets.UdpClient; $u.EnableBroadcast=$true; $u.Client.ReceiveTimeout=2000; $m=[Text.Encoding]::ASCII.GetBytes('MEULAUNCHER?'); $alvos=@('255.255.255.255'); Get-NetIPAddress -AddressFamily IPv4 | ?{$_.PrefixLength -eq 24 -and $_.IPAddress -notlike '127.*'} | %%{ $alvos += ($_.IPAddress -replace '\d+$','255') }; foreach($t in 1..4){ foreach($a in $alvos){ try{[void]$u.Send($m,$m.Length,$a,8081)}catch{} }; try{ $de=New-Object Net.IPEndPoint([Net.IPAddress]::Any,0); $r=[Text.Encoding]::ASCII.GetString($u.Receive([ref]$de)); if($r -eq 'MEULAUNCHER!'){ Start-Process ('http://'+$de.Address+':8080'); exit 0 } }catch{} }; exit 1"
if errorlevel 1 (
  echo Nao achei. Confira se estao na mesma rede e se o launcher esta aberto.
  echo Voce tambem pode digitar no navegador o endereco que o botao Computador mostra.
  pause
)
