//! Outbound message policy. The JNI entry point accepts only scalar values.
#![no_std]

fn may_send(secret_only: bool, is_secret_chat: bool) -> bool {
    !secret_only || is_secret_chat
}

#[no_mangle]
pub extern "system" fn Java_dev_durgram_OutboundPolicy_permits(
    _env: *mut core::ffi::c_void,
    _receiver: *mut core::ffi::c_void,
    secret_only: u8,
    is_secret_chat: u8,
) -> u8 {
    u8::from(may_send(secret_only != 0, is_secret_chat != 0))
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn unrestricted_allows_both_chat_types() {
        assert!(may_send(false, false));
        assert!(may_send(false, true));
    }
    #[test]
    fn restricted_allows_only_secret_chats() {
        assert!(!may_send(true, false));
        assert!(may_send(true, true));
    }
}
