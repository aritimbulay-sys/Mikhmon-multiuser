<?php
session_start();
error_reporting(0);
header('Content-Type: application/json');

if (!isset($_SESSION["mikhmon"])) {
    http_response_code(403);
    echo json_encode(array('online' => false));
    exit;
}

$session = isset($_GET['session']) ? $_GET['session'] : '';
$user = $_SESSION['mikhmon'];
session_write_close();

if ($session === '' || $session === 'mikhmon') {
    echo json_encode(array('online' => false));
    exit;
}

include('../include/config.php');
if (file_exists('../include/users_manager.php')) {
    include_once('../include/users_manager.php');
    if ((function_exists('um_is_expired') && um_is_expired($user)) || (function_exists('um_owns') && !um_owns($user, $session))) {
        http_response_code(403);
        echo json_encode(array('online' => false));
        exit;
    }
}

$host = isset($data[$session][1]) ? (explode('!', $data[$session][1])[1] ?? '') : '';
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

echo json_encode(array('online' => $online));
