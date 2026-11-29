# Creates a SIGMA shortcut on your Desktop that uses the project logo (sigma.ico).
# Run:  powershell -ExecutionPolicy Bypass -File create-desktop-shortcut.ps1
$here    = Split-Path -Parent $MyInvocation.MyCommand.Path
$desktop = [Environment]::GetFolderPath('Desktop')
$link    = (New-Object -ComObject WScript.Shell).CreateShortcut("$desktop\SIGMA.lnk")
$link.TargetPath       = "$here\SIGMA.bat"
$link.WorkingDirectory = $here
$link.IconLocation     = "$here\sigma.ico"
$link.WindowStyle      = 7
$link.Description      = "SIGMA - Student Information and Grade Management Application"
$link.Save()
Write-Host "Shortcut created on your Desktop."
