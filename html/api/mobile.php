<?php
/*
 * Lightweight JSON API for BL Mikhmon Android app.
 */
session_start();
error_reporting(0);
header('Content-Type: application/json; charset=utf-8');

include_once('../include/config.php');
include_once('../include/users_manager.php');
include_once('../lib/routeros_api.class.php');
include_once('../lib/formatbytesbites.php');
include_once('../lib/mkcache.php');

// Decrypt helper from config.php / theme
if (!function_exists('decrypt')) {
    function decrypt($string, $key = 128) {
        $result = '';
        $string = base64_decode($string);
        for ($i = 0, $k = strlen($string); $i < $k; $i++) {
            $char = substr($string, $i, 1);
            $keychar = substr($key, ($i % strlen($key)) - 1, 1);
            $char = chr(ord($char) - ord($keychar));
            $result .= $char;
        }
        return $result;
    }
}

function api_out($arr, $code = 200) {
    http_response_code($code);
    echo json_encode($arr, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
    exit;
}

function api_routers_for($user, $data) {
    $list = array();
    if (!function_exists('um_my_routers')) return $list;
    foreach (um_my_routers($user) as $r) {
        if (!isset($data[$r])) continue;
        $host = explode('!', $data[$r][1])[1] ?? '';
        $hname = explode('%', $data[$r][4])[1] ?? $r;
        $curr = explode('&', $data[$r][6])[1] ?? 'Rp';
        $list[] = array(
            'session' => $r,
            'name' => $hname,
            'host' => $host,
            'currency' => $curr,
        );
    }
    return $list;
}

function api_connect($session, $data) {
    if (!isset($data[$session])) {
        api_out(array('ok' => false, 'error' => 'Router tidak ditemukan'), 404);
    }
    $iphost = explode('!', $data[$session][1])[1] ?? '';
    $userhost = explode('@|@', $data[$session][2])[1] ?? '';
    $passwdhost = explode('#|#', $data[$session][3])[1] ?? '';

    $API = new RouterosAPI();
    $API->debug = false;
    $API->timeout = 2;
    $API->attempts = 2;
    $API->delay = 1;

    if (!$API->connect($iphost, $userhost, decrypt($passwdhost))) {
        api_out(array('ok' => false, 'error' => 'Gagal terhubung ke router MikroTik'), 502);
    }
    return $API;
}

function api_rand_str($len, $charset) {
    $out = '';
    $max = strlen($charset) - 1;
    for ($i = 0; $i < $len; $i++) {
        $out .= $charset[random_int(0, $max)];
    }
    return $out;
}

$action = $_REQUEST['action'] ?? '';

if ($action === 'login') {
    $user = trim($_POST['user'] ?? '');
    $pass = $_POST['pass'] ?? '';
    $useradm = explode('<|<', $data['mikhmon'][1] ?? '')[1] ?? '';
    $passadm = explode('>|>', $data['mikhmon'][2] ?? '')[1] ?? '';

    $ok = false;
    if ($user !== '' && $pass !== '') {
        if (function_exists('um_auth') && um_auth($user, $pass)) {
            $ok = true;
        } elseif ($user === $useradm && $pass === decrypt($passadm)) {
            $ok = true;
            if (function_exists('um_add_user') && !um_get($user)) {
                um_add_user($user, $pass, 'admin');
            }
        }
    }
    if (!$ok) {
        if (function_exists('wl_log')) wl_log('login_gagal', 'android username: ' . $user, $user);
        session_write_close();
        api_out(array('ok' => false, 'error' => 'Username atau password salah'), 401);
    }

    $_SESSION['mikhmon'] = $user;
    um_ensure_session_user();
    $expired = function_exists('um_is_expired') && um_is_expired($user);
    $exp_date = function_exists('um_get_expiry') ? um_get_expiry($user) : '';
    if (function_exists('wl_log')) {
        wl_log('login', $expired ? 'android (masa berlaku habis)' : 'android berhasil', $user);
    }
    session_write_close();

    api_out(array(
        'ok' => true,
        'user' => $user,
        'role' => um_role($user),
        'expired' => $expired,
        'expires_at' => $exp_date,
        'routers' => $expired ? array() : api_routers_for($user, $data),
    ));
}

if ($action === 'logout') {
    $u = $_SESSION['mikhmon'] ?? '-';
    if (function_exists('wl_log')) wl_log('logout', 'android keluar', $u);
    session_destroy();
    api_out(array('ok' => true));
}

if (!isset($_SESSION['mikhmon']) || $_SESSION['mikhmon'] === '') {
    session_write_close();
    api_out(array('ok' => false, 'error' => 'Sesi habis, silakan login ulang'), 401);
}

$user = $_SESSION['mikhmon'];
session_write_close();

$expired = function_exists('um_is_expired') && um_is_expired($user);
$exp_date = function_exists('um_get_expiry') ? um_get_expiry($user) : '';

if ($action === 'me') {
    api_out(array(
        'ok' => true,
        'user' => $user,
        'role' => um_role($user),
        'expired' => $expired,
        'expires_at' => $exp_date,
        'routers' => $expired ? array() : api_routers_for($user, $data),
    ));
}

if ($expired) {
    api_out(array(
        'ok' => false,
        'expired' => true,
        'expires_at' => $exp_date,
        'error' => 'Masa berlaku akun Anda telah habis. Silakan hubungi Admin.',
    ), 403);
}

if ($action === 'routers') {
    api_out(array('ok' => true, 'routers' => api_routers_for($user, $data)));
}

$session = $_REQUEST['session'] ?? '';
if ($session === '' || !um_owns($user, $session)) {
    api_out(array('ok' => false, 'error' => 'Akses router ditolak'), 403);
}

if ($action === 'router_status') {
    $host = explode('!', $data[$session][1] ?? '')[1] ?? '';
    $online = false;
    if ($host !== '') {
        $parts = explode(':', $host);
        $ip = trim($parts[0]);
        $port = (isset($parts[1]) && is_numeric($parts[1])) ? (int)$parts[1] : 8728;
        if ($ip !== '') {
            $fp = @fsockopen($ip, $port, $errno, $errstr, 0.8);
            if ($fp) {
                fclose($fp);
                $online = true;
            }
        }
    }
    api_out(array('ok' => true, 'online' => $online));
}

$API = api_connect($session, $data);

if ($action === 'dashboard') {
    $identity = $API->comm('/system/identity/print')[0]['name'] ?? $session;
    $clock = $API->comm('/system/clock/print')[0] ?? array();
    $res = $API->comm('/system/resource/print')[0] ?? array();
    $rb = $API->comm('/system/routerboard/print')[0] ?? array();
    $users_count = (int)$API->comm('/ip/hotspot/user/print', array('count-only' => ''));
    $active_count = (int)$API->comm('/ip/hotspot/active/print', array('count-only' => ''));

    $tz = $clock['time-zone-name'] ?? 'Asia/Jakarta';
    if ($tz !== '') @date_default_timezone_set($tz);

    $livereport = explode('@!@', $data[$session][11] ?? '')[1] ?? '';
    $currency = explode('&', $data[$session][6] ?? '')[1] ?? 'Rp';
    $today_vcr = 0;
    $today_inc = 0;
    $month_vcr = 0;
    $month_inc = 0;

    if ($livereport !== 'disable') {
        $thisD = str_pad(date('d'), 2, '0', STR_PAD_LEFT);
        $thisM = strtolower(date('M'));
        $thisY = date('Y');
        $idhr = $thisM . '/' . $thisD . '/' . $thisY;
        $idbl = $thisM . $thisY;
        $sales = mk_sales_cached($API, $session, $idbl, 120);
        foreach ($sales as $row) {
            $parts = explode('-|-', $row['name'] ?? '');
            $price = (float)($parts[3] ?? 0);
            $month_vcr++;
            $month_inc += $price;
            if (($parts[0] ?? '') === $idhr) {
                $today_vcr++;
                $today_inc += $price;
            }
        }
    }
    $API->disconnect();

    api_out(array(
        'ok' => true,
        'identity' => $identity,
        'date' => $clock['date'] ?? '',
        'time' => $clock['time'] ?? '',
        'uptime' => isset($res['uptime']) ? formatDTM($res['uptime']) : '-',
        'board' => $res['board-name'] ?? '-',
        'model' => $rb['model'] ?? '-',
        'version' => $res['version'] ?? '-',
        'cpu_load' => (int)($res['cpu-load'] ?? 0),
        'free_memory' => isset($res['free-memory']) ? formatBytes($res['free-memory'], 2) : '-',
        'free_hdd' => isset($res['free-hdd-space']) ? formatBytes($res['free-hdd-space'], 2) : '-',
        'users_count' => $users_count,
        'active_count' => $active_count,
        'currency' => $currency,
        'today_vcr' => $today_vcr,
        'today_income' => $today_inc,
        'month_vcr' => $month_vcr,
        'month_income' => $month_inc,
    ));
}

if ($action === 'profiles') {
    $rows = $API->comm('/ip/hotspot/user/profile/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $onlogin = $r['on-login'] ?? '';
            $price = '';
            $validity = '';
            if (strpos($onlogin, ':put (",') !== false) {
                $parts = explode(',', $onlogin);
                $price = trim($parts[2] ?? '');
                $validity = trim($parts[3] ?? '');
            }
            $out[] = array(
                'name' => $r['name'] ?? '',
                'rate_limit' => $r['rate-limit'] ?? '',
                'shared_users' => $r['shared-users'] ?? '1',
                'price' => $price,
                'validity' => $validity,
            );
        }
    }
    api_out(array('ok' => true, 'profiles' => $out));
}

if ($action === 'users') {
    $prof = $_REQUEST['profile'] ?? '';
    $query = ($prof !== '' && $prof !== 'all') ? array('?profile' => $prof) : array();
    $rows = $API->comm('/ip/hotspot/user/print', $query);
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'password' => $r['password'] ?? '',
                'profile' => $r['profile'] ?? '',
                'uptime' => isset($r['uptime']) ? formatDTM($r['uptime']) : '0s',
                'limit_uptime' => $r['limit-uptime'] ?? '',
                'bytes_in' => formatBytes((float)($r['bytes-in'] ?? 0), 1),
                'bytes_out' => formatBytes((float)($r['bytes-out'] ?? 0), 1),
                'comment' => $r['comment'] ?? '',
                'disabled' => (($r['disabled'] ?? 'false') === 'true'),
            );
        }
    }
    api_out(array('ok' => true, 'users' => $out));
}

if ($action === 'active') {
    $rows = $API->comm('/ip/hotspot/active/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'user' => $r['user'] ?? '',
                'address' => $r['address'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'uptime' => isset($r['uptime']) ? formatDTM($r['uptime']) : '0s',
                'bytes_in' => formatBytes((float)($r['bytes-in'] ?? 0), 1),
                'bytes_out' => formatBytes((float)($r['bytes-out'] ?? 0), 1),
                'server' => $r['server'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'active' => $out));
}

if ($action === 'add_user') {
    $name = trim($_POST['name'] ?? '');
    $pass = $_POST['password'] ?? '';
    $profile = trim($_POST['profile'] ?? 'default');
    $timelimit = trim($_POST['timelimit'] ?? '');
    $comment = trim($_POST['comment'] ?? '');
    if ($name === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'Username wajib diisi'), 400);
    }
    $params = array(
        'name' => $name,
        'password' => $pass,
        'profile' => $profile,
    );
    if ($timelimit !== '') $params['limit-uptime'] = $timelimit;
    if ($comment !== '') $params['comment'] = $comment;
    $res = $API->comm('/ip/hotspot/user/add', $params);
    $API->disconnect();
    if (isset($res['!trap'])) {
        api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah user'), 400);
    }
    api_out(array('ok' => true, 'name' => $name, 'password' => $pass, 'profile' => $profile));
}

if ($action === 'generate_vouchers') {
    $qty = max(1, min(100, (int)($_POST['qty'] ?? 1)));
    $mode = ($_POST['mode'] ?? 'vc') === 'up' ? 'up' : 'vc';
    $userl = max(3, min(10, (int)($_POST['userl'] ?? 6)));
    $prefix = trim($_POST['prefix'] ?? '');
    $char = $_POST['char'] ?? 'mix';
    $profile = trim($_POST['profile'] ?? 'default');
    $timelimit = trim($_POST['timelimit'] ?? '');
    $comment = trim($_POST['comment'] ?? '');

    $lower = 'abcdefghijkmnopqrstuvwxyz';
    $upper = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
    $nums = '23456789';
    $charset = $lower . $nums;
    if ($char === 'num') $charset = '0123456789';
    elseif ($char === 'lower') $charset = $lower;
    elseif ($char === 'upper') $charset = $upper;
    elseif ($char === 'upplow') $charset = $lower . $upper;
    elseif ($char === 'mix1') $charset = $upper . $nums;
    elseif ($char === 'mix2') $charset = $lower . $upper . $nums;

    $commt = $mode . '-' . rand(100, 999) . '-' . date('m.d.y') . ($comment !== '' ? '-' . $comment : '');
    $created = array();

    for ($i = 0; $i < $qty; $i++) {
        $u = $prefix . api_rand_str($userl, $charset);
        $p = ($mode === 'vc') ? $u : api_rand_str($userl, $charset);
        $params = array(
            'name' => $u,
            'password' => $p,
            'profile' => $profile,
            'comment' => $commt,
        );
        if ($timelimit !== '') $params['limit-uptime'] = $timelimit;
        $res = $API->comm('/ip/hotspot/user/add', $params);
        if (!isset($res['!trap'])) {
            $created[] = array('user' => $u, 'password' => $p, 'profile' => $profile);
        }
    }
    $API->disconnect();

    api_out(array('ok' => true, 'count' => count($created), 'comment' => $commt, 'vouchers' => $created));
}

if ($action === 'user_action') {
    $op = $_POST['op'] ?? '';
    $id = $_POST['id'] ?? '';
    if ($id === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'ID tidak valid'), 400);
    }
    if ($op === 'enable') {
        $API->comm('/ip/hotspot/user/enable', array('.id' => $id));
    } elseif ($op === 'disable') {
        $API->comm('/ip/hotspot/user/disable', array('.id' => $id));
    } elseif ($op === 'remove') {
        $API->comm('/ip/hotspot/user/remove', array('.id' => $id));
    } elseif ($op === 'kick_active') {
        $API->comm('/ip/hotspot/active/remove', array('.id' => $id));
    } else {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'Operasi tidak dikenal'), 400);
    }
    $API->disconnect();
    api_out(array('ok' => true));
}

$API->disconnect();
api_out(array('ok' => false, 'error' => 'Action tidak valid'), 400);
