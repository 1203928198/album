// The mini-program canvas cannot decode SVG avatars through getImageInfo.
export function marketingPosterAvatarSource(src) {
 const value=String(src||'');
 return /(?:\.svg|\/svg)(?:[?#]|$)/i.test(value)?'/static/avatar-default.png':value;
}
