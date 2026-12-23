module.exports = process.env.PRESSWERK_NPM_ASSETS
  ? require("daisyui/theme").default
  : require("../../deps/daisyui/packages/bundle/daisyui-theme")
