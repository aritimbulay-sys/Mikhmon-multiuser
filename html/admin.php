<?php
/*
 *  Copyright (C) 2018 Laksamadi Guko.
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
session_start();
// hide all error
error_reporting(0);

// buffer handled by nginx gzip

// check url
$url = $_SERVER['REQUEST_URI'];

// load session MikroTik
$session = $_GET['session'];
$id = $_GET['id'];
$c = $_GET['c'];
$router = $_GET['router'];
$logo = $_GET['logo'];

$ids = array(
  "editor",
  "uplogo",
  "settings",
);

// lang
include('./lang/isocodelang.php');
include('./include/lang.php');
include('./lang/'.$langid.'.php');

// quick bt
include('./include/quickbt.php');

// theme
include('./include/theme.php');
include('./settings/settheme.php');
include('./settings/setlang.php');
if ($_SESSION['theme'] == "") {
    $theme = $theme;
    $themecolor = $themecolor;
  } else {
    $theme = $_SESSION['theme'];
    $themecolor = $_SESSION['themecolor'];
}


// load config
include_once('./include/headhtml.php');
include('./include/config.php');
include('./include/readcfg.php');
include_once('./include/users_manager.php');

include_once('./lib/routeros_api.class.php');
include_once('./lib/formatbytesbites.php');
?>
    
<?php
if (isset($_SESSION["mikhmon"]) && function_exists('um_ensure_session_user')) {
  um_ensure_session_user();
}
if (isset($_SESSION["mikhmon"]) && !empty($session) && function_exists('um_owns')) {
  if (!um_owns($_SESSION["mikhmon"], $session)) {
    echo "<script>window.location='./admin.php?id=sessions'</script>";
    exit;
  }
}
if ($id == "login" || substr($url, -9) == "admin.php") {

  if (isset($_POST['login'])) {
    $user = $_POST['user'];
    $pass = $_POST['pass'];
    $login_ok = false;
    if (function_exists('um_auth') && um_auth($user, $pass)) {
      $login_ok = true;
    } elseif ($user == $useradm && $pass == decrypt($passadm)) {
      $login_ok = true;
      // ensure legacy admin exists in users.json
      if (function_exists('um_add_user') && !um_get($user)) {
        um_add_user($user, $pass, "admin");
      }
    }
    if ($login_ok) {
      $_SESSION["mikhmon"] = $user;
      um_ensure_session_user();
      wl_log('login', (function_exists('um_is_expired') && um_is_expired($user)) ? 'berhasil (masa berlaku habis)' : 'berhasil', $user);
      echo "<script>window.location='./admin.php?id=sessions'</script>";
    } else {
      wl_log('login_gagal', 'username: ' . $user, $user);
      $error = '<div style="width: 100%; padding:5px 0px 5px 0px; border-radius:5px;" class="bg-danger"><i class="fa fa-ban"></i> Alert!<br>Invalid username or password.</div>';
    }
  }
  

  include_once('./include/login.php');
} elseif (!isset($_SESSION["mikhmon"])) {
  echo "<script>window.location='./admin.php?id=login'</script>";
} elseif ($id == "logout") {
  include_once('./include/menu.php');
  echo "<b class='cl-w'><i class='fa fa-circle-o-notch fa-spin' style='font-size:24px'></i> Logout...</b>";
  wl_log('logout', 'keluar');
  session_destroy();
  echo "<script>window.location='./admin.php?id=login'</script>";
} elseif (function_exists('um_is_expired') && um_is_expired($_SESSION["mikhmon"])) {
  include_once('./include/menu.php');
  $exp_date = um_get_expiry($_SESSION["mikhmon"]);
  ?>
  <div class="row" style="margin-top:40px;">
    <div class="col-12" style="max-width:560px;margin:0 auto;">
      <div class="card" style="border:1px solid rgba(239,68,68,.45);">
        <div class="card-header" style="background:rgba(239,68,68,.12);">
          <h3 class="card-title" style="color:#fca5a5;"><i class="fa fa-exclamation-triangle"></i> Masa Berlaku Akun Telah Habis</h3>
        </div>
        <div class="card-body" style="padding:24px;line-height:1.6;">
          <p style="margin-top:0;">
            Halo <b><?= htmlspecialchars($_SESSION["mikhmon"]); ?></b>, masa berlaku akun Anda telah habis pada tanggal <b><?= htmlspecialchars($exp_date); ?></b>.
          </p>
          <p>
            Silakan hubungi <b>Admin</b> untuk memperpanjang masa berlaku akun Anda agar dapat mengakses router kembali.
          </p>
          <div style="margin-top:18px;">
            <a href="./admin.php?id=logout" class="btn bg-danger"><i class="fa fa-sign-out"></i> Logout</a>
          </div>
        </div>
      </div>
    </div>
  </div>
  <?php
} elseif (substr($url, -1) == "/" || substr($url, -4) == ".php") {
  echo "<script>window.location='./admin.php?id=sessions'</script>";

} elseif ($id == "sessions") {
  $_SESSION["connect"] = "";
  include_once('./include/menu.php');
  include_once('./settings/sessions.php');
  /*echo '
  <script type="text/javascript">
    document.getElementById("sessname").onkeypress = function(e) {
    var chr = String.fromCharCode(e.which);
    if (" _!@#$%^&*()+=;|?,~".indexOf(chr) >= 0)
        return false;
    };
    </script>';*/
} elseif ($id == "settings" && !(isset($_SESSION["mikhmon"]) && um_is_admin($_SESSION["mikhmon"]))) {
  echo "<script>window.location='./admin.php?id=sessions'</script>";
} elseif ($id == "settings" && !empty($session) || $id == "settings" && !empty($router)) {
  include_once('./include/menu.php');
  include_once('./settings/settings.php');
  echo '
  <script type="text/javascript">
    document.getElementById("sessname").onkeypress = function(e) {
    var chr = String.fromCharCode(e.which);
    if (" _!@#$%^&*()+=;|?,~".indexOf(chr) >= 0)
        return false;
    };
    </script>';
} elseif ($id == "connect"  && !empty($session)) {
  ini_set("max_execution_time",5);  
  include_once('./include/menu.php');
  $API = new RouterosAPI();
  $API->debug = false;
  if ($API->connect($iphost, $userhost, decrypt($passwdhost))){
    $_SESSION["connect"] = "<b class='text-green'>Connected</b>";
    echo "<script>window.location='./?session=" . $session . "'</script>";
  } else {
    $_SESSION["connect"] = "<b class='text-red'>Not Connected</b>";
    $nl = '\n';
    if ($currency == in_array($currency, $cekindo['indo'])) {
      echo "<script>alert('Mikhmon not connected!".$nl."Silakan periksa kembali IP, User, Password dan port API harus enable.".$nl."Jika menggunakan koneksi VPN, pastikan VPN tersebut terkoneksi.')</script>";
    }else{
      echo "<script>alert('Mikhmon not connected!".$nl."Please check the IP, User, Password and port API must be enabled.')</script>";
    }
    if($c == "settings"){
      echo "<script>window.location='./admin.php?id=settings&session=" . $session . "'</script>";
    }else{
      echo "<script>window.location='./admin.php?id=sessions'</script>";
    }
  }
} elseif ($id == "uplogo"  && !empty($session)) {
  include_once('./include/menu.php');
  include_once('./settings/uplogo.php');
} elseif ($id == "reboot"  && !empty($session)) {
  include_once('./process/reboot.php');
} elseif ($id == "shutdown"  && !empty($session)) {
  include_once('./process/shutdown.php');
} elseif ($id == "remove-session" && $session != "") {
  include_once('./include/menu.php');
  if (isset($_SESSION["mikhmon"]) && function_exists('um_owns') && !um_owns($_SESSION["mikhmon"], $session)) {
    echo "<script>window.location='./admin.php?id=sessions'</script>";
    exit;
  }
  wl_log('hapus_router', $session);
  $fc = file("./include/config.php" );
  $f = fopen("./include/config.php", "w");
  $q = "'";
  $rem = '$data['.$q.$session.$q.']';
  foreach ($fc as $line) {
    if (!strstr($line, $rem))
      fputs($f, $line);
  }
  fclose($f);
  if (function_exists('um_remove_router_all')) {
    um_remove_router_all($session);
  } elseif (isset($_SESSION["mikhmon"]) && function_exists('um_remove_router')) {
    um_remove_router($_SESSION["mikhmon"], $session);
  }
  echo "<script>window.location='./admin.php?id=sessions'</script>";
} elseif ($id == "about") {
  include_once('./include/menu.php');
  include_once('./include/about.php');
} elseif ($id == "logout") {
  include_once('./include/menu.php');
  echo "<b class='cl-w'><i class='fa fa-circle-o-notch fa-spin' style='font-size:24px'></i> Logout...</b>";
  wl_log('logout', 'keluar');
  session_destroy();
  echo "<script>window.location='./admin.php?id=login'</script>";
} elseif ($id == "remove-logo" && $logo != ""  && !empty($session)) {
  include_once('./include/menu.php');
  $logopath = "./img/";
  $remlogo = $logopath . basename($logo);
  if (!isset($_SESSION["mikhmon"]) || !function_exists('um_owns_logo') || um_owns_logo($_SESSION["mikhmon"], basename($logo))) {
    wl_log('hapus_logo', basename($logo));
    unlink("$remlogo");
    if (function_exists('um_remove_logo_all')) {
      um_remove_logo_all(basename($logo));
    }
  }
  echo "<script>window.location='./admin.php?id=uplogo&session=" . $session . "'</script>";
} elseif ($id == "editor"  && !empty($session) && !(isset($_SESSION["mikhmon"]) && um_is_admin($_SESSION["mikhmon"]))) {
  echo "<script>window.location='./admin.php?id=sessions'</script>";
} elseif ($id == "editor"  && !empty($session)) {
  include_once('./include/menu.php');
  include_once('./settings/vouchereditor.php');
} elseif ($id == "password") {
  include_once('./include/menu.php');
  include_once('./settings/changepass.php');
} elseif ($id == "weblog") {
  include_once('./include/menu.php');
  include_once('./include/weblog_page.php');
} elseif ($id == "users") {
  include_once('./include/menu.php');
  include_once('./include/users_page.php');
} elseif (empty($id)) {
  echo "<script>window.location='./admin.php?id=sessions'</script>";
} elseif(in_array($id, $ids) && empty($session)){
	echo "<script>window.location='./admin.php?id=sessions'</script>";
}
?>
<script src="js/mikhmon-ui.<?= $theme; ?>.min.js"></script>
<script src="js/mikhmon.js?t=<?= str_replace(" ","_",date("Y-m-d H:i:s")); ?>"></script>
<?php include('./include/info.php'); ?>
</body>
</html>

